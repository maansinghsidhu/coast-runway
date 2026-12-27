package com.northfield.coastrunway.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.coastrunway.R
import com.northfield.coastrunway.data.preferences.ThemePreference
import com.northfield.coastrunway.domain.SimulationInput
import com.northfield.coastrunway.ui.canvas.SequenceFanChartCanvas
import com.northfield.coastrunway.ui.canvas.YearByYearLedgerView
import com.northfield.coastrunway.ui.canvas.formatCompactUsd
import com.northfield.coastrunway.ui.components.ParameterDock
import com.northfield.coastrunway.ui.components.formatUsdWhole
import com.northfield.coastrunway.ui.sheets.WorkbenchSheetHost
import com.northfield.coastrunway.ui.theme.CoastRunwayTheme
import com.northfield.coastrunway.ui.theme.TabularMetricStyle
import java.io.File
import java.util.Locale

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CoastRunwayRoot(
    viewModel: CoastRunwayViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val activeMessage = state.statusMessage ?: state.entitlement.statusMessage ?: state.cloudSync.statusMessage
    LaunchedEffect(activeMessage) {
        if (!activeMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(activeMessage)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = state.activeSheet != null) {
        viewModel.closeSheet()
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.parseBrokerageUri(uri)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.parseBrokerageUri(uri)
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(viewModel.buildCsvExportText().toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(viewModel.buildBackupJson().toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

    val useDarkTheme = when (state.preferences.themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }

    CoastRunwayTheme(
        darkTheme = useDarkTheme,
        dynamicColor = state.preferences.dynamicColorEnabled,
    ) {
        CoastRunwayScaffoldSurface(
            state = state,
            snackbarHostState = snackbarHostState,
            viewModel = viewModel,
            onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
            onPickImage = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onSaveCsv = { saveCsvLauncher.launch("coastrunway-schedule.csv") },
            onSaveJson = { saveJsonLauncher.launch("coastrunway-backup.json") },
            onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CoastRunwayScaffoldSurface(
    state: CoastRunwayUiState,
    snackbarHostState: SnackbarHostState,
    viewModel: CoastRunwayViewModel,
    onPickPdf: () -> Unit,
    onPickImage: () -> Unit,
    onSaveCsv: () -> Unit,
    onSaveJson: () -> Unit,
    onImportJson: () -> Unit,
) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true }
            .testTag("coastrunway_root"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            WorkbenchLayout(
                state = state,
                onOpenSheet = viewModel::openSheet,
                onSetCanvasMode = viewModel::setCanvasViewMode,
                onCrashAgeScrub = { age ->
                    viewModel.updateSimulationInput { it.copy(crashAge = age) }
                },
                onSelectDockTab = viewModel::selectDockTab,
                onUpdateInput = viewModel::updateSimulationInput,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }

        WorkbenchSheetHost(
            state = state,
            onDismiss = viewModel::closeSheet,
            onOpenSheet = viewModel::openSheet,
            onApplyFireMode = viewModel::applyFireMode,
            onPickBrokerageImage = onPickImage,
            onPickBrokeragePdf = onPickPdf,
            onParseSampleStatement = viewModel::parseSampleBrokerageStatement,
            onApplyAllocation = viewModel::applyParsedAllocation,
            onShareCsv = {
                shareTextOrCsv(
                    context = context,
                    filename = "coastrunway-schedule.csv",
                    mimeType = "text/csv",
                    content = viewModel.buildCsvExportText(),
                )
            },
            onSaveCsv = onSaveCsv,
            onShareSummary = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "CoastRunway Projection")
                    putExtra(Intent.EXTRA_TEXT, viewModel.buildPlainTextExport())
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Runway Summary"))
            },
            onExportProPdf = {
                viewModel.generateProPdfReport { pdfFile ->
                    shareFile(context, pdfFile, "application/pdf", "Share CoastRunway PDF Report")
                }
            },
            onSaveBackupJson = onSaveJson,
            onImportBackupJson = onImportJson,
            onPurchaseProduct = viewModel::launchProPurchase,
            onRestorePurchases = viewModel::restorePurchases,
            onToggleProPreview = viewModel::setProPreviewEnabled,
            onSignInGoogle = {
                val activityContext = context as? Activity ?: context
                viewModel.signInGoogle(activityContext)
            },
            onSignOutGoogle = viewModel::signOutGoogle,
            onSyncCloud = viewModel::syncToCloud,
            onRestoreCloud = viewModel::restoreFromCloud,
            onToggleDynamicColor = viewModel::setDynamicColorEnabled,
            onSetThemePreference = viewModel::setThemePreference,
            onSelectScenario = viewModel::selectScenario,
            onSaveScenario = viewModel::saveCurrentScenario,
            onDeleteScenario = viewModel::deleteScenario,
        )
    }
}

@Composable
private fun WorkbenchLayout(
    state: CoastRunwayUiState,
    onOpenSheet: (WorkbenchSheet) -> Unit,
    onSetCanvasMode: (CanvasViewMode) -> Unit,
    onCrashAgeScrub: (Int) -> Unit,
    onSelectDockTab: (DockTab) -> Unit,
    onUpdateInput: ((SimulationInput) -> SimulationInput) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth >= 720.dp
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1.15f).fillMaxHeight()) {
                    ActuarialHeaderBar(state = state, onOpenSheet = onOpenSheet)
                    SimulationKpiStrip(state = state, onSetCanvasMode = onSetCanvasMode)
                    SimulationCanvasPanel(
                        state = state,
                        onCrashAgeScrub = onCrashAgeScrub,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
                ParameterDock(
                    input = state.activeInput,
                    activeTab = state.activeDockTab,
                    onSelectTab = onSelectDockTab,
                    onUpdateInput = onUpdateInput,
                    modifier = Modifier.weight(0.85f).fillMaxHeight(),
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    ActuarialHeaderBar(state = state, onOpenSheet = onOpenSheet)
                    SimulationKpiStrip(state = state, onSetCanvasMode = onSetCanvasMode)
                    SimulationCanvasPanel(
                        state = state,
                        onCrashAgeScrub = onCrashAgeScrub,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
                ParameterDock(
                    input = state.activeInput,
                    activeTab = state.activeDockTab,
                    onSelectTab = onSelectDockTab,
                    onUpdateInput = onUpdateInput,
                    modifier = Modifier.weight(0.85f).fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ActuarialHeaderBar(
    state: CoastRunwayUiState,
    onOpenSheet: (WorkbenchSheet) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        AssistChip(
            onClick = { onOpenSheet(WorkbenchSheet.SCENARIO_PICKER) },
            label = {
                Text(
                    text = state.activeInput.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingIcon = { Icon(Icons.Default.ExpandMore, contentDescription = null) },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(min = 48.dp)
                .testTag("scenario_picker_chip"),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.isPro) {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.badge_pro),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            IconButton(
                onClick = { onOpenSheet(WorkbenchSheet.COMPARE) },
                modifier = Modifier.testTag("header_compare_btn"),
            ) {
                Icon(Icons.Default.CompareArrows, contentDescription = stringResource(R.string.action_compare))
            }
            IconButton(
                onClick = { onOpenSheet(WorkbenchSheet.AI_IMPORT) },
                modifier = Modifier.testTag("header_ai_btn"),
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = stringResource(R.string.action_ai_import))
            }
            IconButton(
                onClick = { onOpenSheet(WorkbenchSheet.EXPORT) },
                modifier = Modifier.testTag("header_export_btn"),
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = stringResource(R.string.action_export))
            }
            IconButton(
                onClick = { onOpenSheet(WorkbenchSheet.PRO_STUDIO) },
                modifier = Modifier.testTag("header_pro_btn"),
            ) {
                Icon(Icons.Default.Tune, contentDescription = stringResource(R.string.action_pro_studio))
            }
        }
    }
}

@Composable
private fun SimulationKpiStrip(
    state: CoastRunwayUiState,
    onSetCanvasMode: (CanvasViewMode) -> Unit,
) {
    val res = state.simulationResult
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val pctTxt = String.format(Locale.US, "%.0f%%", res.coastProgressPct)
                Text(
                    text = stringResource(
                        R.string.kpi_freedom_headline_fmt,
                        pctTxt,
                        res.coastFreedomAge,
                        res.coastFreedomYear,
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("kpi_freedom_headline"),
                )
                val targetTxt = formatCompactUsd(res.coastFireTargetToday)
                val drawTxt = formatUsdWhole(res.safeMonthlyDrawAtRetirement)
                Text(
                    text = stringResource(R.string.kpi_target_draw_fmt, targetTxt, drawTxt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SurvivalBadge(survivalOddsPct = res.survivalOddsPct)
        }

        CanvasModeToggleRow(
            coastProgressPct = res.coastProgressPct,
            canvasViewMode = state.canvasViewMode,
            onSetCanvasMode = onSetCanvasMode,
        )
    }
}

@Composable
private fun CanvasModeToggleRow(
    coastProgressPct: Double,
    canvasViewMode: CanvasViewMode,
    onSetCanvasMode: (CanvasViewMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LinearProgressIndicator(
            progress = { (coastProgressPct / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(1f)
                .height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .widthIn(min = 156.dp)
                .heightIn(min = 48.dp),
        ) {
            SegmentedButton(
                selected = canvasViewMode == CanvasViewMode.FAN_CHART,
                onClick = { onSetCanvasMode(CanvasViewMode.FAN_CHART) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("toggle_fan_chart"),
            ) {
                Text(
                    text = stringResource(R.string.view_fan),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SegmentedButton(
                selected = canvasViewMode == CanvasViewMode.LEDGER,
                onClick = { onSetCanvasMode(CanvasViewMode.LEDGER) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("toggle_ledger"),
            ) {
                Text(
                    text = stringResource(R.string.view_ledger),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SurvivalBadge(survivalOddsPct: Double) {
    val healthy = survivalOddsPct >= 85.0
    val containerColor = if (healthy) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (healthy) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier
            .background(color = containerColor, shape = RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("kpi_survival_badge"),
    ) {
        Text(
            text = String.format(Locale.US, "%.1f%%", survivalOddsPct),
            style = TabularMetricStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.label_survival),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
        )
    }
}

@Composable
private fun SimulationCanvasPanel(
    state: CoastRunwayUiState,
    onCrashAgeScrub: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state.canvasViewMode) {
        CanvasViewMode.FAN_CHART -> SequenceFanChartCanvas(
            result = state.simulationResult,
            onCrashAgeScrub = onCrashAgeScrub,
            modifier = modifier,
        )
        CanvasViewMode.LEDGER -> YearByYearLedgerView(
            result = state.simulationResult,
            modifier = modifier,
        )
    }
}

private fun shareTextOrCsv(
    context: android.content.Context,
    filename: String,
    mimeType: String,
    content: String,
) {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, filename)
    outFile.writeText(content, Charsets.UTF_8)
    shareFile(context, outFile, mimeType, "Share $filename")
}

private fun shareFile(
    context: android.content.Context,
    file: File,
    mimeType: String,
    chooserTitle: String,
) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}
