package com.railtrace.mailimporter.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.railtrace.mailimporter.AppContainer
import com.railtrace.mailimporter.export.JourneyXmlExporter
import com.railtrace.mailimporter.export.XmlExportPart
import com.railtrace.mailimporter.mail.MailCredentials
import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.model.MailFolderInfo
import com.railtrace.mailimporter.model.MailProvider
import com.railtrace.mailimporter.model.ReviewJourney
import com.railtrace.mailimporter.model.ScanProgress
import com.railtrace.mailimporter.storage.MailAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

enum class ReviewFilter(val displayName: String) {
    ALL("全部"),
    ABNORMAL("异常"),
    EXCLUDED("已排除"),
}

data class MainUiState(
    val accounts: List<MailAccount> = emptyList(),
    val scanning: Boolean = false,
    val savingAccount: Boolean = false,
    val progress: ScanProgress = ScanProgress(),
    val journeys: List<ReviewJourney> = emptyList(),
    val selectedPassenger: String = "",
    val includeUnnamed: Boolean = true,
    val reviewFilter: ReviewFilter = ReviewFilter.ALL,
    val folderOptions: Map<String, List<MailFolderInfo>> = emptyMap(),
    val selectedFolders: Map<String, Set<String>> = emptyMap(),
    val exportParts: List<XmlExportPart> = emptyList(),
    val message: String = "",
    val error: String = "",
) {
    fun visibleJourneys(): List<ReviewJourney> = journeys.filter(::matchesReview)

    internal fun matchesReview(item: ReviewJourney): Boolean {
        val passenger = item.journey.passengerName
        val passengerMatches = if (passenger.isBlank()) includeUnnamed else passenger == selectedPassenger
        return passengerMatches && when (reviewFilter) {
            ReviewFilter.ALL -> true
            ReviewFilter.ABNORMAL -> !item.journey.isValid || item.journey.warnings.isNotEmpty()
            ReviewFilter.EXCLUDED -> item.excludedReason.isNotBlank()
        }
    }
}

class MainViewModel(private val container: AppContainer) : ViewModel() {
    private val mutableState = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = mutableState.asStateFlow()
    private var scanJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            container.accountRepository.observeAccounts()
                .catch { error -> mutableState.update { it.copy(error = friendlyError(error)) } }
                .collect { accounts ->
                    mutableState.update { it.copy(accounts = accounts) }
                    if (accounts.isNotEmpty() && mutableState.value.journeys.isEmpty()) {
                        loadCached()
                    }
                }
        }
    }

    fun saveAccount(
        id: String? = null,
        provider: MailProvider,
        displayName: String,
        email: String,
        authCode: String,
        remember: Boolean,
        onResult: (String?) -> Unit,
    ) {
        viewModelScope.launch {
            mutableState.update { it.copy(savingAccount = true, error = "", message = "") }
            runCatching {
                container.mailGateway.testConnection(
                    MailCredentials(provider, email.trim(), authCode.trim()),
                )
                container.accountRepository.save(
                    id = id,
                    provider = provider,
                    displayName = displayName,
                    email = email,
                    authCode = authCode,
                    rememberAuthCode = remember,
                )
            }.onSuccess {
                mutableState.update {
                    it.copy(savingAccount = false, message = "邮箱连接成功并已保存")
                }
                onResult(null)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                container.diagnostics.error(
                    "account/save-failed",
                    error,
                    mapOf("provider" to provider.name),
                )
                val message = friendlyError(error)
                mutableState.update { it.copy(savingAccount = false, error = message) }
                onResult(message)
            }
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            container.accountRepository.delete(accountId)
            mutableState.update { it.copy(message = "账号及本地扫描数据已删除") }
        }
    }

    fun scan(
        temporaryAuthCodes: Map<String, String>,
        fromDate: String,
        forceFull: Boolean,
    ) {
        if (mutableState.value.scanning) return
        scanJob = viewModelScope.launch {
            mutableState.update {
                it.copy(scanning = true, progress = ScanProgress(), error = "", message = "", exportParts = emptyList())
            }
            runCatching {
                val from = fromDate.trim().takeIf(String::isNotEmpty)?.let {
                    LocalDate.parse(it).atStartOfDay(ZoneId.systemDefault()).toInstant()
                }
                container.scanRepository.scanAll(
                    temporaryAuthCodes = temporaryAuthCodes,
                    folderSelections = mutableState.value.selectedFolders,
                    from = from,
                    forceFull = forceFull,
                ) { progress ->
                    mutableState.update { it.copy(progress = progress) }
                }
            }.onSuccess { journeys ->
                val passenger = journeys.map { it.journey.passengerName }
                    .filter(String::isNotBlank)
                    .groupingBy { it }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key.orEmpty()
                mutableState.update {
                    it.copy(
                        scanning = false,
                        journeys = journeys,
                        selectedPassenger = passenger,
                        message = "识别完成：${journeys.count { item -> item.journey.isValid }} 条行程",
                    )
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                container.diagnostics.error("scan/failed", error)
                mutableState.update {
                    it.copy(scanning = false, error = friendlyError(error))
                }
            }
        }
    }

    fun loadFolders(accountId: String, temporaryAuthCode: String) {
        viewModelScope.launch {
            val account = mutableState.value.accounts.firstOrNull { it.id == accountId } ?: return@launch
            val authCode = account.savedAuthCode.ifBlank { temporaryAuthCode.trim() }
            if (authCode.isBlank()) {
                mutableState.update { it.copy(error = "请先输入本次扫描授权码") }
                return@launch
            }
            runCatching {
                container.mailGateway.listFolders(
                    MailCredentials(account.provider, account.email, authCode, accountId = account.id),
                )
            }.onSuccess { folders ->
                mutableState.update { state ->
                    state.copy(
                        folderOptions = state.folderOptions + (accountId to folders),
                        selectedFolders = state.selectedFolders + (
                            accountId to folders.filter { it.defaultSelected }.map { it.fullName }.toSet()
                            ),
                        message = "已读取 ${folders.size} 个邮件夹",
                        error = "",
                    )
                }
            }.onFailure { error ->
                mutableState.update { it.copy(error = friendlyError(error)) }
            }
        }
    }

    fun toggleFolder(accountId: String, folderName: String) {
        mutableState.update { state ->
            val selected = state.selectedFolders[accountId].orEmpty().toMutableSet()
            if (!selected.add(folderName)) selected.remove(folderName)
            state.copy(selectedFolders = state.selectedFolders + (accountId to selected))
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        mutableState.update { it.copy(scanning = false, message = "扫描已取消") }
    }

    fun setPassenger(passenger: String) {
        mutableState.update { it.copy(selectedPassenger = passenger, exportParts = emptyList()) }
    }

    fun setIncludeUnnamed(include: Boolean) {
        mutableState.update { it.copy(includeUnnamed = include, exportParts = emptyList()) }
    }

    fun setReviewFilter(filter: ReviewFilter) {
        mutableState.update { it.copy(reviewFilter = filter, exportParts = emptyList()) }
    }

    fun toggleJourney(id: String) {
        mutableState.update { state ->
            state.copy(
                journeys = state.journeys.map {
                    if (it.id == id && it.journey.isValid) it.copy(selected = !it.selected) else it
                },
                exportParts = emptyList(),
            )
        }
    }

    fun setAllVisible(selected: Boolean) {
        mutableState.update { state ->
            state.copy(
                journeys = state.journeys.map { item ->
                    if (state.matchesReview(item) && item.journey.isValid) {
                        item.copy(selected = selected)
                    } else {
                        item
                    }
                },
                exportParts = emptyList(),
            )
        }
    }

    fun updateJourney(id: String, journey: JourneyDraft) {
        mutableState.update {
            it.copy(
                journeys = it.journeys.map { item ->
                    if (item.id == id) {
                        item.copy(journey = journey, selected = journey.isValid)
                    } else {
                        item
                    }
                },
                exportParts = emptyList(),
            )
        }
    }

    fun removeJourney(id: String) {
        mutableState.update {
            it.copy(
                journeys = it.journeys.filterNot { item -> item.id == id },
                exportParts = emptyList(),
            )
        }
    }

    fun prepareExport() {
        val state = mutableState.value
        val selected = state.visibleJourneys()
            .filter { it.selected && it.journey.isValid }
            .map { it.journey }
        runCatching { JourneyXmlExporter.export(selected) }
            .onSuccess { parts ->
                mutableState.update {
                    it.copy(
                        exportParts = parts,
                        message = "已生成 ${selected.size} 条行程的 XML",
                        error = "",
                    )
                }
            }
            .onFailure { error ->
                mutableState.update { it.copy(error = friendlyError(error)) }
            }
    }

    fun clearNotice() {
        mutableState.update { it.copy(message = "", error = "") }
    }

    private fun loadCached() {
        viewModelScope.launch {
            val journeys = container.scanRepository.loadReviewJourneys()
            if (journeys.isNotEmpty()) {
                val passenger = journeys.firstOrNull {
                    it.journey.passengerName.isNotBlank()
                }?.journey?.passengerName.orEmpty()
                mutableState.update {
                    it.copy(journeys = journeys, selectedPassenger = passenger)
                }
            }
        }
    }

    private fun friendlyError(error: Throwable): String {
        val message = error.message.orEmpty()
        return when {
            message.contains("AuthenticationFailed", true) ||
                message.contains("LOGIN", true) -> "登录失败，请确认已开启 IMAP 并使用客户端授权码"
            message.contains("ID", true) &&
                message.contains("163", true) -> "163 邮箱拒绝 IMAP ID，请稍后重试或检查客户端授权设置"
            message.contains("not enabled", true) ||
                message.contains("未开启", true) -> "邮箱 IMAP 服务未开启，请先在邮箱设置中启用"
            message.contains("too many", true) ||
                message.contains("rate", true) ||
                message.contains("limit", true) -> "邮箱服务器限流，请稍后重试"
            message.contains("decode", true) ||
                message.contains("content", true) -> "邮件正文损坏或编码不受支持"
            message.contains("timeout", true) -> "连接超时，请检查网络后重试"
            message.contains("Text", true) ||
                message.contains("LocalDate", true) -> "日期格式无效，请使用 YYYY-MM-DD"
            message.contains("SSL", true) -> "邮箱安全连接失败，请检查系统时间和网络"
            message.isNotBlank() -> message
            else -> "操作失败：${error::class.java.simpleName}"
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(container) as T
    }
}
