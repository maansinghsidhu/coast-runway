package com.northfield.coastrunway.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.coastrunway.R
import com.northfield.coastrunway.domain.FireMode
import com.northfield.coastrunway.domain.SimulationInput
import com.northfield.coastrunway.ui.DockTab
import com.northfield.coastrunway.ui.theme.TabularMetricStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ParameterDock(
    input: SimulationInput,
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    onUpdateInput: ((SimulationInput) -> SimulationInput) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            )
            .padding(top = 6.dp, bottom = 10.dp),
    ) {
        TabRow(
            selectedTabIndex = activeTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Tab(
                selected = activeTab == DockTab.COAST_INPUTS,
                onClick = { onSelectTab(DockTab.COAST_INPUTS) },
                modifier = Modifier.testTag("dock_tab_coast"),
                text = {
                    Text(
                        text = stringResource(R.string.tab_coast),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            Tab(
                selected = activeTab == DockTab.WITHDRAWAL_CRASH,
                onClick = { onSelectTab(DockTab.WITHDRAWAL_CRASH) },
                modifier = Modifier.testTag("dock_tab_crash"),
                text = {
                    Text(
                        text = stringResource(R.string.tab_crash_swr),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            Tab(
                selected = activeTab == DockTab.MILESTONES_TAX,
                onClick = { onSelectTab(DockTab.MILESTONES_TAX) },
                modifier = Modifier.testTag("dock_tab_tax"),
                text = {
                    Text(
                        text = stringResource(R.string.tab_tax_pension),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                DockTab.COAST_INPUTS -> CoastInputsPanel(input = input, onUpdateInput = onUpdateInput)
                DockTab.WITHDRAWAL_CRASH -> WithdrawalCrashPanel(input = input, onUpdateInput = onUpdateInput)
                DockTab.MILESTONES_TAX -> MilestonesTaxPanel(input = input, onUpdateInput = onUpdateInput)
            }
        }
    }
}

@Composable
private fun CoastInputsPanel(
    input: SimulationInput,
    onUpdateInput: ((SimulationInput) -> SimulationInput) -> Unit,
) {
    FireModeSelectorRow(selectedMode = input.fireMode, onSelectMode = { mode ->
        onUpdateInput { it.copy(fireMode = mode) }
    })

    ParameterStepperRow(
        label = stringResource(R.string.label_current_portfolio),
        valueText = formatUsdWhole(input.currentPortfolio),
        value = input.currentPortfolio.toFloat(),
        range = 10_000f..2_500_000f,
        stepAmount = 10_000.0,
        testTagPrefix = "portfolio",
        onValueChange = { next -> onUpdateInput { it.copy(currentPortfolio = next.toDouble()) } },
        onStep = { delta ->
            onUpdateInput { it.copy(currentPortfolio = (it.currentPortfolio + delta).coerceAtLeast(0.0)) }
        },
    )

    ParameterStepperRow(
        label = stringResource(R.string.label_monthly_contribution),
        valueText = stringResource(R.string.unit_per_month_fmt, formatUsdWhole(input.monthlyContribution)),
        value = input.monthlyContribution.toFloat(),
        range = 0f..10_000f,
        stepAmount = 250.0,
        testTagPrefix = "contribution",
        onValueChange = { next -> onUpdateInput { it.copy(monthlyContribution = next.toDouble()) } },
        onStep = { delta ->
            onUpdateInput { it.copy(monthlyContribution = (it.monthlyContribution + delta).coerceAtLeast(0.0)) }
        },
    )

    ParameterStepperRow(
        label = stringResource(R.string.label_target_retire_age),
        valueText = stringResource(R.string.unit_age_fmt, input.targetRetirementAge),
        value = input.targetRetirementAge.toFloat(),
        range = (input.currentAge + 1).toFloat()..80f,
        stepAmount = 1.0,
        testTagPrefix = "retire_age",
        onValueChange = { next -> onUpdateInput { it.copy(targetRetirementAge = next.roundToInt()) } },
        onStep = { delta ->
            onUpdateInput { it.copy(targetRetirementAge = it.targetRetirementAge + delta.toInt()) }
        },
    )

    if (input.fireMode == FireMode.BARISTA) {
        ParameterStepperRow(
            label = stringResource(R.string.label_barista_income),
            valueText = stringResource(R.string.unit_per_month_fmt, formatUsdWhole(input.baristaMonthlyIncome)),
            value = input.baristaMonthlyIncome.toFloat(),
            range = 0f..6_000f,
            stepAmount = 200.0,
            testTagPrefix = "barista_income",
            onValueChange = { next -> onUpdateInput { it.copy(baristaMonthlyIncome = next.toDouble()) } },
            onStep = { delta ->
                onUpdateInput { it.copy(baristaMonthlyIncome = (it.baristaMonthlyIncome + delta).coerceAtLeast(0.0)) }
            },
        )
    }

    ParameterStepperRow(
        label = stringResource(R.string.label_nominal_inflation),
        valueText = String.format(
            Locale.US,
            "%.1f%% / %.1f%%",
            input.expectedNominalReturnPct,
            input.inflationPct,
        ),
        value = input.expectedNominalReturnPct.toFloat(),
        range = 3.0f..12.0f,
        stepAmount = 0.5,
        testTagPrefix = "nominal_return",
        onValueChange = { next -> onUpdateInput { it.copy(expectedNominalReturnPct = next.toDouble()) } },
        onStep = { delta ->
            onUpdateInput { it.copy(expectedNominalReturnPct = it.expectedNominalReturnPct + delta) }
        },
    )
}

@Composable
private fun FireModeSelectorRow(
    selectedMode: FireMode,
    onSelectMode: (FireMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FireMode.entries.forEach { mode ->
            val label = when (mode) {
                FireMode.COAST -> stringResource(R.string.mode_coast)
                FireMode.BARISTA -> stringResource(R.string.mode_barista)
                FireMode.FULL_FIRE -> stringResource(R.string.mode_full_fire)
            }
            FilterChip(
                selected = selectedMode == mode,
                onClick = { onSelectMode(mode) },
                label = { Text(label, maxLines = 1) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("mode_chip_${mode.name.lowercase(Locale.US)}"),
            )
        }
    }
}

@Composable
private fun WithdrawalCrashPanel(
    input: SimulationInput,
    onUpdateInput: ((SimulationInput) -> SimulationInput) -> Unit,
) {
    ParameterStepperRow(
        label = stringResource(R.string.label_crash_year),
        valueText = stringResource(R.string.unit_age_fmt, input.crashAge),
        value = input.crashAge.toFloat(),
        range = input.currentAge.toFloat()..input.lifeExpectancyAge.toFloat(),
        stepAmount = 1.0,
        testTagPrefix = "crash_age",
        onValueChange = { next -> onUpdateInput { it.copy(crashAge = next.roundToInt()) } },
        onStep = { delta -> onUpdateInput { it.copy(crashAge = it.crashAge + delta.toInt()) } },
    )

    ParameterStepperRow(
        label = stringResource(R.string.label_crash_depth),
        valueText = String.format(Locale.US, "-%.0f%%", input.crashDepthPct),
        value = input.crashDepthPct.toFloat(),
        range = 0f..60f,
        stepAmount = 5.0,
        testTagPrefix = "crash_depth",
        onValueChange = { next -> onUpdateInput { it.copy(crashDepthPct = next.toDouble()) } },
        onStep = { delta ->
            onUpdateInput { it.copy(crashDepthPct = (it.crashDepthPct + delta).coerceIn(0.0, 65.0)) }
        },
    )

    ParameterStepperRow(
        label = stringResource(R.string.label_annual_spending),
        valueText = stringResource(R.string.unit_per_year_fmt, formatUsdWhole(input.annualRetirementSpending)),
        value = input.annualRetirementSpending.toFloat(),
        range = 20_000f..200_000f,
        stepAmount = 2_000.0,
        testTagPrefix = "annual_spending",
        onValueChange = { next -> onUpdateInput { it.copy(annualRetirementSpending = next.toDouble()) } },
        onStep = { delta ->
            onUpdateInput {
                it.copy(annualRetirementSpending = (it.annualRetirementSpending + delta).coerceAtLeast(10_000.0))
            }
        },
    )

    ParameterStepperRow(
        label = stringResource(R.string.label_swr),
        valueText = String.format(Locale.US, "%.2f%%", input.safeWithdrawalRatePct),
        value = input.safeWithdrawalRatePct.toFloat(),
        range = 2.5f..6.5f,
        stepAmount = 0.25,
        testTagPrefix = "swr",
        onValueChange = { next -> onUpdateInput { it.copy(safeWithdrawalRatePct = next.toDouble()) } },
        onStep = { delta -> onUpdateInput { it.copy(safeWithdrawalRatePct = it.safeWithdrawalRatePct + delta) } },
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.label_guardrails),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.guardrails_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = input.guardrailsEnabled,
            onCheckedChange = { enabled -> onUpdateInput { it.copy(guardrailsEnabled = enabled) } },
            modifier = Modifier.testTag("guardrails_switch"),
        )
    }
}

@Composable
private fun MilestonesTaxPanel(
    input: SimulationInput,
    onUpdateInput: ((SimulationInput) -> SimulationInput) -> Unit,
) {
    ParameterStepperRow(
        label = stringResource(R.string.label_current_age),
        valueText = stringResource(R.string.unit_age_fmt, input.currentAge),
        value = input.currentAge.toFloat(),
        range = 18f..75f,
        stepAmount = 1.0,
        testTagPrefix = "current_age",
        onValueChange = { next -> onUpdateInput { it.copy(currentAge = next.roundToInt()) } },
        onStep = { delta -> onUpdateInput { it.copy(currentAge = it.currentAge + delta.toInt()) } },
    )

    ParameterStepperRow(
        label = stringResource(R.string.label_pension_ss),
        valueText = stringResource(
            R.string.value_pension_at_fmt,
            formatUsdWhole(input.pensionMonthlyBenefit),
            input.pensionStartAge,
        ),
        value = input.pensionMonthlyBenefit.toFloat(),
        range = 0f..5_000f,
        stepAmount = 150.0,
        testTagPrefix = "pension_benefit",
        onValueChange = { next -> onUpdateInput { it.copy(pensionMonthlyBenefit = next.toDouble()) } },
        onStep = { delta ->
            onUpdateInput {
                it.copy(pensionMonthlyBenefit = (it.pensionMonthlyBenefit + delta).coerceAtLeast(0.0))
            }
        },
    )

    ParameterStepperRow(
        label = stringResource(R.string.label_tax_drag_er),
        valueText = stringResource(
            R.string.value_tax_er_fmt,
            String.format(Locale.US, "%.2f%%", input.taxDragPct + input.expenseRatioPct),
            String.format(Locale.US, "%.2f%%", input.expenseRatioPct),
        ),
        value = input.taxDragPct.toFloat(),
        range = 0.0f..2.5f,
        stepAmount = 0.1,
        testTagPrefix = "tax_drag",
        onValueChange = { next -> onUpdateInput { it.copy(taxDragPct = next.toDouble()) } },
        onStep = { delta ->
            onUpdateInput { it.copy(taxDragPct = (it.taxDragPct + delta).coerceIn(0.0, 5.0)) }
        },
    )

    ParameterStepperRow(
        label = stringResource(R.string.label_volatility_stddev),
        valueText = String.format(Locale.US, "%.1f%%", input.volatilityStdDevPct),
        value = input.volatilityStdDevPct.toFloat(),
        range = 5.0f..25.0f,
        stepAmount = 1.0,
        testTagPrefix = "volatility",
        onValueChange = { next -> onUpdateInput { it.copy(volatilityStdDevPct = next.toDouble()) } },
        onStep = { delta -> onUpdateInput { it.copy(volatilityStdDevPct = it.volatilityStdDevPct + delta) } },
    )
}

@Composable
private fun ParameterStepperRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    stepAmount: Double,
    testTagPrefix: String,
    onValueChange: (Float) -> Unit,
    onStep: (Double) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueText,
                style = TabularMetricStyle.copy(
                    fontSize = MaterialTheme.typography.labelLarge.fontSize,
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("${testTagPrefix}_value"),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val decreaseCd = stringResource(R.string.cd_decrease_fmt, label)
            val increaseCd = stringResource(R.string.cd_increase_fmt, label)
            FilledTonalIconButton(
                onClick = { onStep(-stepAmount) },
                modifier = Modifier
                    .semantics { contentDescription = decreaseCd }
                    .testTag("${testTagPrefix}_dec"),
            ) {
                Icon(Icons.Default.Remove, contentDescription = null)
            }
            Slider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = onValueChange,
                valueRange = range,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
                    .testTag("${testTagPrefix}_slider"),
            )
            FilledTonalIconButton(
                onClick = { onStep(stepAmount) },
                modifier = Modifier
                    .semantics { contentDescription = increaseCd }
                    .testTag("${testTagPrefix}_inc"),
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
            }
        }
    }
}

fun formatUsdWhole(amount: Double): String = String.format(Locale.US, "$%,d", amount.roundToInt())
