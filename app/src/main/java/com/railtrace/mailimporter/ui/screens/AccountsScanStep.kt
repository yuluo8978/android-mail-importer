package com.railtrace.mailimporter.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.model.MailFolderInfo
import com.railtrace.mailimporter.model.MailProvider
import com.railtrace.mailimporter.model.ScanProgress
import com.railtrace.mailimporter.storage.MailAccount
import com.railtrace.mailimporter.ui.MainUiState
import com.railtrace.mailimporter.ui.MainViewModel
import com.railtrace.mailimporter.ui.components.DaylightField
import com.railtrace.mailimporter.ui.components.DaylightGlyph
import com.railtrace.mailimporter.ui.components.DaylightIcon
import com.railtrace.mailimporter.ui.components.DaylightSwitch
import com.railtrace.mailimporter.ui.components.DaylightTag
import com.railtrace.mailimporter.ui.components.GlassButton
import com.railtrace.mailimporter.ui.components.GlassCard
import com.railtrace.mailimporter.ui.components.MicrosoftMark
import com.railtrace.mailimporter.ui.components.PrimaryGradientButton
import com.railtrace.mailimporter.ui.components.RoundCheckMark
import com.railtrace.mailimporter.ui.components.describe
import com.railtrace.mailimporter.ui.components.tabular
import com.railtrace.mailimporter.ui.theme.Daylight
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun AccountsScanStep(
    state: MainUiState,
    viewModel: MainViewModel,
    temporaryCodes: MutableMap<String, String>,
    validCount: Int,
    onAdd: () -> Unit,
    onOutlook: () -> Unit,
    onEdit: (MailAccount) -> Unit,
    onReview: () -> Unit,
) {
    var forceFull by rememberSaveable { mutableStateOf(false) }
    var fromDate by rememberSaveable { mutableStateOf("") }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item("privacy") { PrivacyCard() }
        item("accounts") {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("邮箱账号", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${state.accounts.size} 个已配置", style = MaterialTheme.typography.labelMedium.tabular(), color = Daylight.Muted)
            }
        }
        items(state.accounts, key = { it.id }) { account ->
            AccountCard(
                account = account,
                temporaryCode = temporaryCodes[account.id].orEmpty(),
                onTemporaryCodeChange = { temporaryCodes[account.id] = it },
                folderOptions = state.folderOptions[account.id].orEmpty(),
                selectedFolders = state.selectedFolders[account.id].orEmpty(),
                onLoadFolders = { viewModel.loadFolders(account.id, temporaryCodes[account.id].orEmpty()) },
                onToggleFolder = { viewModel.toggleFolder(account.id, it) },
                onEdit = { onEdit(account) },
                onDelete = {
                    temporaryCodes.remove(account.id)
                    viewModel.deleteAccount(account.id)
                },
            )
        }
        item("connect") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton("添加邮箱", onAdd, Modifier.weight(1f), icon = DaylightIcon.PLUS)
                GlassButton("登录 Outlook", onOutlook, Modifier.weight(1f), icon = DaylightIcon.MAIL)
            }
        }
        item("scan") {
            ScanConsole(
                fromDate = fromDate,
                onDateChange = { fromDate = it },
                forceFull = forceFull,
                onForceFullChange = { forceFull = it },
                canScan = state.accounts.isNotEmpty(),
                progress = state.progress.takeIf { state.scanning },
                onStart = { viewModel.scan(temporaryCodes.toMap(), fromDate, forceFull) },
                onCancel = viewModel::cancelScan,
            )
        }
        if (state.journeys.isNotEmpty() && !state.scanning) {
            item("review") {
                GlassCard(border = Daylight.Line, color = Daylight.Tint, onClick = onReview) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "已识别 $validCount 条有效行程",
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                color = Daylight.BlueInk,
                            )
                            Text("去审核乘车人与异常项", style = MaterialTheme.typography.bodySmall, color = Daylight.Muted)
                        }
                        Text("→", color = Daylight.Link, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyCard() {
    GlassCard(brush = Daylight.SuccessGradient, border = Color(0xFFCDF2E5)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(38.dp).background(Daylight.Highlight, Daylight.Field),
                contentAlignment = Alignment.Center,
            ) {
                DaylightGlyph(DaylightIcon.SHIELD, Daylight.SuccessInk, Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("IMAPS 只读 · 本机 AES-GCM 加密", color = Daylight.SuccessInk, fontWeight = FontWeight.Bold)
                Text("不改变邮件已读状态，不保存原文或附件，无业务服务器", style = MaterialTheme.typography.bodySmall, color = Daylight.Muted)
            }
        }
    }
}

@Composable
private fun AccountCard(
    account: MailAccount,
    temporaryCode: String,
    onTemporaryCodeChange: (String) -> Unit,
    folderOptions: List<MailFolderInfo>,
    selectedFolders: Set<String>,
    onLoadFolders: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by rememberSaveable(account.id) { mutableStateOf(false) }
    GlassCard(Modifier.animateContentSize(), padding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.Top) {
            ProviderMark(account.provider)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    account.displayName,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("${account.provider.displayName} · ${maskEmail(account.email)}", color = Daylight.Muted, style = MaterialTheme.typography.bodySmall)
                if (account.savedAuthCode.isNotBlank()) {
                    DaylightTag("Keystore 已加密", Daylight.SuccessInk, Daylight.SuccessTint)
                }
            }
            Row {
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(if (account.provider == MailProvider.OUTLOOK) "重新授权" else "编辑")
                }
                TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("删除", color = Daylight.DangerInk)
                }
            }
        }
        if (account.savedAuthCode.isBlank()) {
            DaylightField(
                "本次扫描授权码",
                temporaryCode,
                onTemporaryCodeChange,
                Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = PasswordVisualTransformation(),
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassButton(
                if (expanded) "收起邮件夹" else "选择邮件夹（${selectedFolders.size}）",
                onClick = {
                    expanded = !expanded
                    if (expanded && folderOptions.isEmpty()) onLoadFolders()
                },
                icon = DaylightIcon.FOLDER,
            )
            if (expanded) TextButton(onClick = onLoadFolders) { Text("刷新邮件夹") }
        }
        if (expanded && folderOptions.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().background(Daylight.Tint, Daylight.Tile).padding(horizontal = 8.dp)) {
                folderOptions.forEach { folder ->
                    val checked = folder.fullName in selectedFolders
                    Row(
                        Modifier.fillMaxWidth().clip(Daylight.Field)
                            .toggleable(checked, enabled = folder.selectable, role = Role.Checkbox) { onToggleFolder(folder.fullName) }
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RoundCheckMark(checked, enabled = folder.selectable)
                        Text(folder.displayName, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderMark(provider: MailProvider) {
    if (provider == MailProvider.OUTLOOK) {
        MicrosoftMark()
        return
    }
    val (label, color) = when (provider) {
        MailProvider.QQ -> "QQ" to Color(0xFF0077CC)
        MailProvider.NETEASE_163 -> "163" to Color(0xFFC73645)
        MailProvider.NETEASE_126 -> "126" to Color(0xFFAB3146)
        MailProvider.GMAIL -> "G" to Color(0xFF356ABD)
        MailProvider.OUTLOOK -> error("Outlook uses the Microsoft mark")
    }
    Box(Modifier.size(38.dp).background(color, Daylight.Field), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScanConsole(
    fromDate: String,
    onDateChange: (String) -> Unit,
    forceFull: Boolean,
    onForceFullChange: (Boolean) -> Unit,
    canScan: Boolean,
    progress: ScanProgress?,
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    GlassCard {
        if (progress == null) {
            DaylightSwitch(
                title = "强制全量重扫",
                subtitle = "关闭时只读取上次扫描后的新增邮件",
                checked = forceFull,
                onCheckedChange = onForceFullChange,
            )
            DaylightField(
                "扫描起始日期（可选）",
                fromDate,
                onDateChange,
                Modifier.fillMaxWidth(),
                placeholder = "YYYY-MM-DD",
                trailingIcon = {
                    IconButton(onClick = { showCalendar = true }, modifier = Modifier.describe("打开日期选择器")) {
                        DaylightGlyph(DaylightIcon.CALENDAR, Daylight.Link, Modifier.size(21.dp))
                    }
                },
            )
            PrimaryGradientButton(
                if (forceFull) "扫描全部历史邮件" else "扫描新增邮件",
                onStart,
                Modifier.fillMaxWidth(),
                enabled = canScan,
            )
        } else {
            ScanProgressTile(progress)
            GlassButton("取消扫描", onCancel, Modifier.fillMaxWidth(), danger = true)
        }
    }
    if (showCalendar) ScanDatePicker(fromDate, onDismiss = { showCalendar = false }, onPick = {
        onDateChange(it)
        showCalendar = false
    })
}

@Composable
private fun ScanProgressTile(progress: ScanProgress) {
    Column(
        Modifier.fillMaxWidth().background(Daylight.Tint, Daylight.Tile).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(progress.message.ifBlank { "正在连接邮箱…" }, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = Daylight.BlueInk)
            if (progress.candidates > 0) {
                Text("${progress.processed} / ${progress.candidates}", style = MaterialTheme.typography.labelMedium.tabular(), color = Daylight.BlueInk)
            }
        }
        val meter = Modifier.fillMaxWidth().height(7.dp).clip(Daylight.Pill)
        if (progress.candidates > 0) {
            val fraction = (progress.processed.toFloat() / progress.candidates).coerceIn(0f, 1f)
            Box(meter.background(Daylight.Line)) {
                Box(Modifier.fillMaxWidth(fraction).height(7.dp).background(Daylight.PrimaryGradient, Daylight.Pill))
            }
        } else {
            LinearProgressIndicator(modifier = meter, color = Daylight.Sky, trackColor = Daylight.Line)
        }
        if (progress.folder.isNotBlank()) DaylightTag(progress.folder, Daylight.BlueInk, Color.White)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScanDatePicker(value: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val initialDate = runCatching { LocalDate.parse(value) }.getOrNull()
        ?.takeIf { it.year in 1900..2100 }
        ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    val picker = rememberDatePickerState(initialSelectedDateMillis = initialDate, yearRange = 1900..2100)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        confirmButton = {
            TextButton(
                onClick = {
                    picker.selectedDateMillis?.let {
                        onPick(Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate().toString())
                    }
                },
                enabled = picker.selectedDateMillis != null,
            ) { Text("确定") }
        },
    ) {
        DatePicker(state = picker, showModeToggle = false)
    }
}

private fun maskEmail(email: String): String {
    val at = email.indexOf('@')
    if (at <= 1) return "***"
    return email.take(2) + "***" + email.substring(at)
}
