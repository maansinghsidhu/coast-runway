package com.northfield.coastrunway.ui.sheets

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.coastrunway.BuildConfig
import com.northfield.coastrunway.data.ai.ParsedBrokerageAllocation
import com.northfield.coastrunway.data.billing.ProOffering
import com.northfield.coastrunway.data.preferences.ThemePreference
import com.northfield.coastrunway.domain.FireMode
import com.northfield.coastrunway.domain.ScenarioComparisonRow
import com.northfield.coastrunway.ui.AiParseUiState
import com.northfield.coastrunway.ui.CoastRunwayUiState
import com.northfield.coastrunway.ui.WorkbenchSheet
import com.northfield.coastrunway.ui.canvas.formatCompactUsd
import com.northfield.coastrunway.ui.components.formatUsdWhole
import com.northfield.coastrunway.ui.theme.TabularMetricStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun WorkbenchSheetHost(
    state: CoastRunwayUiState,
    onDismiss: () -> Unit,
    onOpenSheet: (WorkbenchSheet) -> Unit,
    onApplyFireMode: (FireMode) -> Unit,
    onPickBrokerageImage: () -> Unit,
    onPickBrokeragePdf: () -> Unit,
    onParseSampleStatement: () -> Unit,
    onApplyAllocation: (ParsedBrokerageAllocation) -> Unit,
    onShareCsv: () -> Unit,
    onSaveCsv: () -> Unit,
    onShareSummary: () -> Unit,
    onExportProPdf: () -> Unit,
    onSaveBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
    onPurchaseProduct: (Activity, String) -> Unit,
    onRestorePurchases: () -> Unit,
    onToggleProPreview: (Boolean) -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSyncCloud: () -> Unit,
    onRestoreCloud: () -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSetThemePreference: (ThemePreference) -> Unit,
    onSelectScenario: (com.northfield.coastrunway.domain.SimulationInput) -> Unit,
    onSaveScenario: (String?) -> Unit,
    onDeleteScenario: (String) -> Unit,
) {
    val active = state.activeSheet ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (active) {
                WorkbenchSheet.COMPARE -> CompareMatrixContent(
                    isPro = state.isPro,
                    rows = state.comparisonRows,
                    activeMode = state.activeInput.fireMode,
                    onApplyMode = {
                        onApplyFireMode(it)
                        onDismiss()
                    },
                    onOpenPro = { onOpenSheet(WorkbenchSheet.PRO_STUDIO) },
                )

                WorkbenchSheet.AI_IMPORT -> BrokerageAiSheetContent(
                    isPro = state.isPro,
                    aiState = state.aiParseState,
                    onPickImage = onPickBrokerageImage,
                    onPickPdf = onPickBrokeragePdf,
                    onParseSample = onParseSampleStatement,
                    onApplyAllocation = onApplyAllocation,
                    onOpenPro = { onOpenSheet(WorkbenchSheet.PRO_STUDIO) },
                )

                WorkbenchSheet.EXPORT -> ExportSheetContent(
                    isPro = state.isPro,
                    onShareCsv = onShareCsv,
                    onSaveCsv = onSaveCsv,
                    onShareSummary = onShareSummary,
                    onExportProPdf = onExportProPdf,
                    onSaveBackupJson = onSaveBackupJson,
                    onImportBackupJson = onImportBackupJson,
                    onOpenPro = { onOpenSheet(WorkbenchSheet.PRO_STUDIO) },
                )

                WorkbenchSheet.PRO_STUDIO -> ProStudioSheetContent(
                    state = state,
                    onPurchaseProduct = onPurchaseProduct,
                    onRestorePurchases = onRestorePurchases,
                    onToggleProPreview = onToggleProPreview,
                    onSignInGoogle = onSignInGoogle,
                    onSignOutGoogle = onSignOutGoogle,
                    onSyncCloud = onSyncCloud,
                    onRestoreCloud = onRestoreCloud,
                    onToggleDynamicColor = onToggleDynamicColor,
                    onSetThemePreference = onSetThemePreference,
                )

                WorkbenchSheet.SCENARIO_PICKER -> ScenarioPickerSheetContent(
                    state = state,
                    onSelectScenario = onSelectScenario,
                    onSaveScenario = onSaveScenario,
                    onDeleteScenario = onDeleteScenario,
                )
            }
        }
    }
}

@Composable
private fun CompareMatrixContent(
    isPro: Boolean,
    rows: List<ScenarioComparisonRow>,
    activeMode: FireMode,
    onApplyMode: (FireMode) -> Unit,
    onOpenPro: () -> Unit,
) {
    Text(
        text = "Coast vs Barista vs Full FIRE",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.testTag("compare_sheet_title"),
    )
    Text(
        text = "Side-by-side matrix computed from your current portfolio, spending & crash marker.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (!isPro) {
        ProLockBanner(
            featureTitle = "Unlock Full Side-by-Side Comparison Matrix",
            detail = "Compare target portfolio, freedom age, survival & monthly draw across all paths.",
            onUpgradeClick = onOpenPro,
        )
    }

    rows.forEach { row ->
        val selected = row.mode == activeMode
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("compare_row_${row.mode.name.lowercase(Locale.US)}"),
            colors = CardDefaults.cardColors(
                containerColor = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            ),
            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(row.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isPro || selected) "Freedom Age ${row.freedomAge}" else "Pro Matrix",
                        style = TabularMetricStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (isPro || selected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MetricMini("Target", formatCompactUsd(row.targetPortfolio))
                        MetricMini("Survival", String.format(Locale.US, "%.1f%%", row.survivalOddsPct))
                        MetricMini("Draw/mo", formatUsdWhole(row.safeMonthlyDraw))
                    }
                    if (isPro && !selected) {
                        OutlinedButton(
                            onClick = { onApplyMode(row.mode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("apply_mode_${row.mode.name.lowercase(Locale.US)}"),
                        ) {
                            Text("Switch Canvas to ${row.label}")
                        }
                    }
                } else {
                    Text(
                        text = "Upgrade to Pro or enable Pro Preview to inspect & switch scenarios.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BrokerageAiSheetContent(
    isPro: Boolean,
    aiState: AiParseUiState,
    onPickImage: () -> Unit,
    onPickPdf: () -> Unit,
    onParseSample: () -> Unit,
    onApplyAllocation: (ParsedBrokerageAllocation) -> Unit,
    onOpenPro: () -> Unit,
) {
    Text(
        text = "Gemini 2.5 Flash Statement Parser",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.testTag("ai_sheet_title"),
    )
    Text(
        text = "Extract asset weights, fund expense ratios & dividend yield from a PDF or screenshot.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = "Privacy notice: Selected brokerage files are sent encrypted via Firebase AI Logic " +
            "(Gemini 2.5 Flash) solely to parse weights & fees and are never used to train models.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (!isPro) {
        ProLockBanner(
            featureTitle = "Pro AI Brokerage Import",
            detail = "Uses Firebase AI Logic (gemini-2.5-flash) to map ETFs, bonds & fees into your simulator.",
            onUpgradeClick = onOpenPro,
        )
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onPickPdf,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("pick_pdf_btn"),
        ) {
            Icon(Icons.Default.Description, contentDescription = null)
            Spacer(Modifier.padding(3.dp))
            Text("Pick PDF", maxLines = 2)
        }
        OutlinedButton(
            onClick = onPickImage,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("pick_image_btn"),
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(Modifier.padding(3.dp))
            Text("Photo Picker", maxLines = 2)
        }
    }

    TextButton(
        onClick = onParseSample,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("parse_sample_btn"),
    ) {
        Text("Run Offline Sample Statement Parse")
    }

    AiParseResultSection(
        aiState = aiState,
        onParseSample = onParseSample,
        onApplyAllocation = onApplyAllocation,
    )
}

@Composable
private fun AiParseResultSection(
    aiState: AiParseUiState,
    onParseSample: () -> Unit,
    onApplyAllocation: (ParsedBrokerageAllocation) -> Unit,
) {
    when (aiState) {
        AiParseUiState.Idle -> Unit
        AiParseUiState.Loading -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.padding(8.dp))
                Text("Parsing statement with Gemini 2.5 Flash...")
            }
        }
        is AiParseUiState.Error -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = aiState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = onParseSample) {
                        Text("Load Sample Statement Instead")
                    }
                }
            }
        }
        is AiParseUiState.Success -> {
            val alloc = aiState.allocation
            val modeLabel = if (aiState.usedOfflineFallback) {
                "Offline preview sample"
            } else {
                "Parsed via Gemini 2.5 Flash"
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_parse_result_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(alloc.institutionName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricMini("Balance", formatCompactUsd(alloc.totalPortfolioValue))
                        MetricMini("Equities", String.format(Locale.US, "%.0f%%", alloc.equitiesWeightPct))
                        MetricMini("ER", String.format(Locale.US, "%.2f%%", alloc.weightedExpenseRatioPct))
                        MetricMini("Yield", String.format(Locale.US, "%.2f%%", alloc.dividendYieldPct))
                    }
                    Button(
                        onClick = { onApplyAllocation(alloc) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("apply_ai_allocation_btn"),
                    ) {
                        Text("Apply Allocation to Canvas")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportSheetContent(
    isPro: Boolean,
    onShareCsv: () -> Unit,
    onSaveCsv: () -> Unit,
    onShareSummary: () -> Unit,
    onExportProPdf: () -> Unit,
    onSaveBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
    onOpenPro: () -> Unit,
) {
    Text(
        text = "Export Runway & Backups",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.testTag("export_sheet_title"),
    )
    Text(
        text = "Free year-by-year CSV & plain-text schedules with spreadsheet formula-injection protection.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onSaveCsv,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("save_csv_btn"),
        ) {
            Icon(Icons.Default.FileDownload, contentDescription = null)
            Spacer(Modifier.padding(3.dp))
            Text("Save CSV", maxLines = 2)
        }
        OutlinedButton(
            onClick = onShareCsv,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("share_csv_btn"),
        ) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(Modifier.padding(3.dp))
            Text("Share CSV", maxLines = 2)
        }
    }

    OutlinedButton(
        onClick = onShareSummary,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("share_summary_btn"),
    ) {
        Text("Share Plain-Text Runway Summary")
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    if (isPro) {
        Button(
            onClick = onExportProPdf,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("export_pdf_btn"),
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
            Spacer(Modifier.padding(4.dp))
            Text("Export Multi-Page PDF Runway Report (Pro)")
        }
    } else {
        ProLockBanner(
            featureTitle = "Branded Multi-Page PDF Runway Report",
            detail = "Includes sequence percentiles, crash-stress ledger & Guyton-Klinger guardrail schedule.",
            onUpgradeClick = onOpenPro,
        )
    }

    BackupJsonRow(
        onSaveBackupJson = onSaveBackupJson,
        onImportBackupJson = onImportBackupJson,
    )
}

@Composable
private fun BackupJsonRow(
    onSaveBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onSaveBackupJson,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("export_json_btn"),
        ) {
            Text("Backup JSON", maxLines = 2)
        }
        OutlinedButton(
            onClick = onImportBackupJson,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("import_json_btn"),
        ) {
            Text("Import JSON", maxLines = 2)
        }
    }
}

@Composable
private fun ProStudioSheetContent(
    state: CoastRunwayUiState,
    onPurchaseProduct: (Activity, String) -> Unit,
    onRestorePurchases: () -> Unit,
    onToggleProPreview: (Boolean) -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSyncCloud: () -> Unit,
    onRestoreCloud: () -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSetThemePreference: (ThemePreference) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    Text(
        text = "CoastRunway Pro & Cloud Sync",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.testTag("pro_studio_title"),
    )
    val studioDescription = if (state.isPro) {
        "Pro active — AI parser, comparison matrix, PDF reports & cloud backup unlocked."
    } else {
        "Free tier stays ad-free & offline forever. Upgrade for AI parsing, PDF reports & cloud sync."
    }
    Text(
        text = studioDescription,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    state.entitlement.offerings.forEach { offering ->
        OfferingCard(
            offering = offering,
            enabled = activity != null,
            onSelect = { if (activity != null) onPurchaseProduct(activity, offering.productId) },
        )
    }

    OutlinedButton(
        onClick = onRestorePurchases,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("restore_purchases_btn"),
    ) {
        Text("Restore Play Purchases")
    }

    if (BuildConfig.DEBUG) {
        ProPreviewDebugCard(
            enabled = state.entitlement.proPreviewEnabled,
            onToggle = onToggleProPreview,
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    CloudSyncSection(
        state = state,
        onSignInGoogle = onSignInGoogle,
        onSignOutGoogle = onSignOutGoogle,
        onSyncCloud = onSyncCloud,
        onRestoreCloud = onRestoreCloud,
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    AppearanceSection(
        state = state,
        onToggleDynamicColor = onToggleDynamicColor,
        onSetThemePreference = onSetThemePreference,
    )
}

@Composable
private fun ProPreviewDebugCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Pro Preview Mode (Test / Offline QA)", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Evaluates Pro workflows without Play Store checkout.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("pro_preview_switch"),
            )
        }
    }
}

@Composable
private fun CloudSyncSection(
    state: CoastRunwayUiState,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSyncCloud: () -> Unit,
    onRestoreCloud: () -> Unit,
) {
    Text(
        text = "Optional Cloud Sync (Tenant ${BuildConfig.FIREBASE_TENANT_ID})",
        style = MaterialTheme.typography.titleMedium,
    )
    if (state.cloudSync.signedInUid == null) {
        val signInLabel = if (state.cloudSync.isFirebaseAvailable) {
            "Sign in with Google (Optional)"
        } else {
            "Cloud Sync Offline Preview"
        }
        OutlinedButton(
            onClick = onSignInGoogle,
            enabled = !state.cloudSync.isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("google_signin_btn"),
        ) {
            Text(signInLabel)
        }
    } else {
        Text(
            text = "Signed in: ${state.cloudSync.signedInEmail ?: state.cloudSync.signedInUid}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSyncCloud,
                enabled = !state.cloudSync.isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null)
                Spacer(Modifier.padding(3.dp))
                Text("Backup Now")
            }
            OutlinedButton(
                onClick = onRestoreCloud,
                enabled = !state.cloudSync.isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Default.CloudDone, contentDescription = null)
                Spacer(Modifier.padding(3.dp))
                Text("Restore")
            }
        }
        TextButton(onClick = onSignOutGoogle) {
            Text("Sign Out")
        }
    }
}

@Composable
private fun AppearanceSection(
    state: CoastRunwayUiState,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSetThemePreference: (ThemePreference) -> Unit,
) {
    Text("Appearance", style = MaterialTheme.typography.titleMedium)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = state.preferences.dynamicColorEnabled,
            onCheckedChange = onToggleDynamicColor,
            modifier = Modifier.testTag("dynamic_color_switch"),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemePreference.entries.forEach { mode ->
            FilterChip(
                selected = state.preferences.themePreference == mode,
                onClick = { onSetThemePreference(mode) },
                label = { Text(mode.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() }) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun OfferingCard(
    offering: ProOffering,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = if (offering.isBestValue) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(offering.title, style = MaterialTheme.typography.titleSmall)
                    if (offering.isBestValue) {
                        Badge(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                text = "BEST VALUE",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
                Text(
                    text = offering.formattedPrice,
                    style = TabularMetricStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Button(
                onClick = onSelect,
                enabled = enabled,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("buy_${offering.productId}"),
            ) {
                Text("Select")
            }
        }
    }
}

@Composable
private fun ScenarioPickerSheetContent(
    state: CoastRunwayUiState,
    onSelectScenario: (com.northfield.coastrunway.domain.SimulationInput) -> Unit,
    onSaveScenario: (String?) -> Unit,
    onDeleteScenario: (String) -> Unit,
) {
    var newName by rememberSaveable { mutableStateOf("") }

    Text(
        text = "Saved Scenarios",
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.testTag("scenarios_sheet_title"),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text("Save as new scenario") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("scenario_name_field"),
        )
        Button(
            onClick = {
                onSaveScenario(newName.ifBlank { null })
                newName = ""
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("save_scenario_btn"),
        ) {
            Text("Save")
        }
    }

    state.savedScenarios.forEach { scenario ->
        ScenarioItemCard(
            scenario = scenario,
            isActive = scenario.id == state.activeInput.id,
            canDelete = state.savedScenarios.size > 1,
            onSelect = { onSelectScenario(scenario) },
            onDelete = { onDeleteScenario(scenario.id) },
        )
    }
}

@Composable
private fun ScenarioItemCard(
    scenario: com.northfield.coastrunway.domain.SimulationInput,
    isActive: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        onClick = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scenario_item_${scenario.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = scenario.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isActive) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Active",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                val portfolioLabel = formatCompactUsd(scenario.currentPortfolio)
                Text(
                    text = "${scenario.fireMode.name} · $portfolioLabel · Retire ${scenario.targetRetirementAge}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_scenario_${scenario.id}"),
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${scenario.name}")
                }
            }
        }
    }
}

@Composable
private fun ProLockBanner(
    featureTitle: String,
    detail: String,
    onUpgradeClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = featureTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Button(
                onClick = onUpgradeClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("upgrade_pro_cta"),
            ) {
                Text("Unlock CoastRunway Pro")
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = TabularMetricStyle.copy(
                fontSize = MaterialTheme.typography.labelLarge.fontSize,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}
