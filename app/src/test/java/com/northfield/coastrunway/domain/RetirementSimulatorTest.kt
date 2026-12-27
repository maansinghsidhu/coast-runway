package com.northfield.coastrunway.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetirementSimulatorTest {

    @Test
    fun `coast fire target and progress follow inflation-adjusted discounting`() {
        val input = SimulationInput(
            currentAge = 35,
            targetRetirementAge = 60,
            lifeExpectancyAge = 90,
            currentPortfolio = 250_000.0,
            annualRetirementSpending = 60_000.0,
            safeWithdrawalRatePct = 4.0,
            pensionMonthlyBenefit = 0.0,
            expectedNominalReturnPct = 7.5,
            inflationPct = 2.5,
            expenseRatioPct = 0.0,
            taxDragPct = 0.0,
        )

        val result = RetirementSimulator.simulate(input, baseCalendarYear = 2026)

        assertEquals(1_500_000.0, result.fullFireNumber, 1.0)
        assertTrue(result.realReturnPct > 4.5 && result.realReturnPct < 5.1)
        assertTrue(result.coastFireTargetToday in 400_000.0..500_000.0)
        assertTrue(result.coastProgressPct in 50.0..65.0)
        assertEquals(57, result.yearlyPoints.size)
    }

    @Test
    fun `barista offset lowers required target portfolio compared to full fire`() {
        val base = SimulationInput(
            currentAge = 34,
            targetRetirementAge = 60,
            baristaMonthlyIncome = 2_000.0,
            annualRetirementSpending = 66_000.0,
            pensionMonthlyBenefit = 0.0,
        )

        val matrix = ScenarioPresets.buildComparisonMatrix(base)
        val coast = matrix.first { it.mode == FireMode.COAST }
        val barista = matrix.first { it.mode == FireMode.BARISTA }
        val full = matrix.first { it.mode == FireMode.FULL_FIRE }

        assertTrue(barista.targetPortfolio < full.targetPortfolio)
        assertTrue(coast.targetPortfolio < full.targetPortfolio)
    }

    @Test
    fun `retirement year crash reduces survival odds compared to no-crash baseline`() {
        val stressed = SimulationInput(
            fireMode = FireMode.FULL_FIRE,
            currentAge = 55,
            targetRetirementAge = 58,
            lifeExpectancyAge = 92,
            currentPortfolio = 1_150_000.0,
            monthlyContribution = 500.0,
            annualRetirementSpending = 64_000.0,
            safeWithdrawalRatePct = 4.5,
            pensionMonthlyBenefit = 500.0,
            crashAge = 58,
            crashDepthPct = 45.0,
            crashRecoveryYears = 2,
            guardrailsEnabled = false,
        )

        val result = RetirementSimulator.simulate(stressed, baseCalendarYear = 2026)

        assertTrue(
            "Expected crash survival (${result.survivalOddsPct}) < baseline (${result.baselineSurvivalOddsNoCrashPct})",
            result.survivalOddsPct < result.baselineSurvivalOddsNoCrashPct,
        )
    }

    @Test
    fun `1000 path monte carlo simulation is deterministic and fast`() {
        val input = SimulationInput()
        val first = RetirementSimulator.simulate(input, baseCalendarYear = 2026)
        val second = RetirementSimulator.simulate(input, baseCalendarYear = 2026)

        assertEquals(first.survivalOddsPct, second.survivalOddsPct, 0.0001)
        assertEquals(first.medianTerminalWealth, second.medianTerminalWealth, 0.01)
        assertTrue(
            "Expected compute time < 250ms, got ${first.computeTimeMicros}us",
            first.computeTimeMicros < 250_000L,
        )
    }

    @Test
    fun `guardrails adjust survival outcomes on volatile sequence`() {
        val base = SimulationInput(
            fireMode = FireMode.FULL_FIRE,
            currentAge = 58,
            targetRetirementAge = 60,
            lifeExpectancyAge = 94,
            currentPortfolio = 1_100_000.0,
            annualRetirementSpending = 62_000.0,
            safeWithdrawalRatePct = 4.75,
            pensionMonthlyBenefit = 400.0,
            crashAge = 60,
            crashDepthPct = 38.0,
        )
        val withGuardrails = RetirementSimulator.simulate(base.copy(guardrailsEnabled = true))
        val fixedSwr = RetirementSimulator.simulate(base.copy(guardrailsEnabled = false))

        assertTrue(withGuardrails.survivalOddsPct >= fixedSwr.survivalOddsPct)
        assertTrue(withGuardrails.guardrailAdjustmentsCount > 0)
    }

    @Test
    fun `normalize clamps invalid bounds safely`() {
        val wild = SimulationInput(
            currentAge = 80,
            targetRetirementAge = 40,
            lifeExpectancyAge = 50,
            currentPortfolio = -50_000.0,
            safeWithdrawalRatePct = 0.2,
            crashAge = 12,
            crashDepthPct = 95.0,
        )
        val normalized = RetirementSimulator.normalize(wild)

        assertTrue(normalized.targetRetirementAge > normalized.currentAge)
        assertTrue(normalized.lifeExpectancyAge > normalized.targetRetirementAge)
        assertEquals(0.0, normalized.currentPortfolio, 0.01)
        assertEquals(1.5, normalized.safeWithdrawalRatePct, 0.01)
        assertEquals(normalized.currentAge, normalized.crashAge)
        assertEquals(70.0, normalized.crashDepthPct, 0.01)
    }
}
