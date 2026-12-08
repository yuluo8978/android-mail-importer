package com.railtrace.mailimporter

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.railtrace.mailimporter.export.ExportFileManager
import com.railtrace.mailimporter.model.MailProvider
import com.railtrace.mailimporter.model.ReviewJourney
import com.railtrace.mailimporter.storage.MailAccount
import com.railtrace.mailimporter.ui.MainUiState
import com.railtrace.mailimporter.ui.MainViewModel
import com.railtrace.mailimporter.ui.components.DaylightCanvas
import com.railtrace.mailimporter.ui.components.FloatingStepBar
import com.railtrace.mailimporter.ui.components.ImportStep
import com.railtrace.mailimporter.ui.components.NoticeCard
import com.railtrace.mailimporter.ui.components.StepHeader
import com.railtrace.mailimporter.ui.screens.AccountEditorSheet
import com.railtrace.mailimporter.ui.screens.AccountsScanStep
import com.railtrace.mailimporter.ui.screens.ExportXmlStep
import com.railtrace.mailimporter.ui.screens.JourneyEditorSheet
import com.railtrace.mailimporter.ui.screens.ReviewExportBar
import com.railtrace.mailimporter.ui.screens.ReviewJourneysStep
import com.railtrace.mailimporter.ui.theme.RailTraceMailImporterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val container = (application as RailTraceApplication).container
        setContent {
            RailTraceMailImporterTheme {
                val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
                val state by viewModel.state.collectAsStateWithLifecycle()
                MainScreen(state, viewModel)
            }
        }
    }
}

@Composable
private fun MainScreen(state: MainUiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(ImportStep.SCAN) }
    val stepStateHolder = rememberSaveableStateHolder()
    var showAccountEditor by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<MailAccount?>(null) }
    var editingJourney by remember { mutableStateOf<ReviewJourney?>(null) }
    val temporaryCodes = remember { mutableStateMapOf<String, String>() }
    val visible = remember(state.journeys, state.selectedPassenger, state.includeUnnamed, state.reviewFilter) {
        state.visibleJourneys()
    }
    val selectedCount = visible.count { it.selected && it.journey.isValid }
    val validCount = remember(state.journeys) {
        state.journeys.count { it.journey.isValid && it.excludedReason.isBlank() }
    }
    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/xml"),
    ) { uri ->
        val part = state.exportParts.singleOrNull()
        if (uri != null && part != null) {
            runCatching { ExportFileManager.writeSingle(context, uri, part) }
                .onSuccess { Toast.makeText(context, "XML 已保存", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, it.message ?: "保存失败", Toast.LENGTH_LONG).show() }
        }
    }
    val chooseDirectory = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null && state.exportParts.isNotEmpty()) {
            runCatching { ExportFileManager.writeToTree(context, uri, state.exportParts) }
                .onSuccess { Toast.makeText(context, "全部 XML 已保存", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, it.message ?: "保存失败", Toast.LENGTH_LONG).show() }
        }
    }

    fun openOutlook(account: MailAccount? = null) {
        context.startActivity(Intent(context, OutlookLoginActivity::class.java).apply {
            if (account != null) {
                putExtra("accountId", account.id)
                putExtra("email", account.email)
                putExtra("name", account.displayName)
            }
        })
    }

    BackHandler(enabled = step != ImportStep.SCAN) {
        step = if (step == ImportStep.EXPORT) ImportStep.REVIEW else ImportStep.SCAN
    }

    DaylightCanvas {
        Column(
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().widthIn(max = 620.dp)
                .fillMaxSize().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StepHeader(step)
            NoticeCard(state.message, state.error, viewModel::clearNotice)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                stepStateHolder.SaveableStateProvider(step.name) {
                    when (step) {
                        ImportStep.SCAN -> AccountsScanStep(
                            state = state,
                            viewModel = viewModel,
                            temporaryCodes = temporaryCodes,
                            validCount = validCount,
                            onAdd = {
                                editingAccount = null
                                showAccountEditor = true
                            },
                            onOutlook = { openOutlook() },
                            onEdit = { account ->
                                if (account.provider == MailProvider.OUTLOOK) {
                                    openOutlook(account)
                                } else {
                                    editingAccount = account
                                    showAccountEditor = true
                                }
                            },
                            onReview = { step = ImportStep.REVIEW },
                        )
                        ImportStep.REVIEW -> ReviewJourneysStep(
                            state = state,
                            visible = visible,
                            selectedCount = selectedCount,
                            viewModel = viewModel,
                            onEdit = { editingJourney = it },
                            onScan = { step = ImportStep.SCAN },
                        )
                        ImportStep.EXPORT -> ExportXmlStep(
                            state = state,
                            selectedCount = selectedCount,
                            onPrepare = viewModel::prepareExport,
                            onSave = {
                                val part = state.exportParts.singleOrNull()
                                if (part != null) createDocument.launch(part.fileName)
                                else chooseDirectory.launch(null)
                            },
                            onCopy = {
                                state.exportParts.singleOrNull()?.let {
                                    ExportFileManager.copy(context, it)
                                    Toast.makeText(context, "XML 已复制", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onShare = { ExportFileManager.share(context, state.exportParts) },
                        )
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (step == ImportStep.REVIEW && state.journeys.isNotEmpty()) {
                    ReviewExportBar(selectedCount) { step = ImportStep.EXPORT }
                }
                FloatingStepBar(step, validCount, selectedCount) { step = it }
            }
        }
    }

    if (showAccountEditor) {
        AccountEditorSheet(
            account = editingAccount,
            saving = state.savingAccount,
            onDismiss = { showAccountEditor = false },
            onSave = { provider, name, email, code, rememberCode, onFailure ->
                viewModel.saveAccount(editingAccount?.id, provider, name, email, code, rememberCode) { error ->
                    if (error == null) showAccountEditor = false else onFailure(error)
                }
            },
        )
    }
    editingJourney?.let { item ->
        JourneyEditorSheet(
            journey = item.journey,
            onDismiss = { editingJourney = null },
            onSave = {
                viewModel.updateJourney(item.id, it)
                editingJourney = null
            },
        )
    }
}
