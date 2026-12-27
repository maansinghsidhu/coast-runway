package com.northfield.coastrunway.domain

import java.time.Year
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

object RetirementSimulator {
    private const val MONTE_CARLO_PATHS = 1_000
    private const val MIN_AGE = 18
    private const val MAX_LIFE_AGE = 105
    private const val MONTHS_PER_YEAR = 12.0

    fun normalize(raw: SimulationInput): SimulationInput {
        val age = raw.currentAge.coerceIn(MIN_AGE, 85)
        val retireAge = raw.targetRetirementAge.coerceIn(age + 1, 90)
        val lifeAge = raw.lifeExpectancyAge.coerceIn(retireAge + 1, MAX_LIFE_AGE)
        return raw.copy(
            currentAge = age,
            targetRetirementAge = retireAge,
            lifeExpectancyAge = lifeAge,
            currentPortfolio = raw.currentPortfolio.coerceAtLeast(0.0),
            monthlyContribution = raw.monthlyContribution.coerceAtLeast(0.0),
            expectedNominalReturnPct = raw.expectedNominalReturnPct.coerceIn(0.0, 20.0),
            volatilityStdDevPct = raw.volatilityStdDevPct.coerceIn(0.5, 40.0),
            inflationPct = raw.inflationPct.coerceIn(0.0, 12.0),
            expenseRatioPct = raw.expenseRatioPct.coerceIn(0.0, 5.0),
            taxDragPct = raw.taxDragPct.coerceIn(0.0, 10.0),
            annualRetirementSpending = raw.annualRetirementSpending.coerceAtLeast(1_200.0),
            safeWithdrawalRatePct = raw.safeWithdrawalRatePct.coerceIn(1.5, 10.0),
            baristaMonthlyIncome = raw.baristaMonthlyIncome.coerceAtLeast(0.0),
            baristaYearsAfterCoast = raw.baristaYearsAfterCoast.coerceIn(1, 30),
            guardrailBandPct = raw.guardrailBandPct.coerceIn(5.0, 50.0),
            guardrailStepPct = raw.guardrailStepPct.coerceIn(2.0, 25.0),
            crashAge = raw.crashAge.coerceIn(age, lifeAge),
            crashDepthPct = raw.crashDepthPct.coerceIn(0.0, 70.0),
            crashRecoveryYears = raw.crashRecoveryYears.coerceIn(1, 5),
            pensionStartAge = raw.pensionStartAge.coerceIn(50, lifeAge),
            pensionMonthlyBenefit = raw.pensionMonthlyBenefit.coerceAtLeast(0.0),
            windfallAge = raw.windfallAge.coerceIn(age, lifeAge),
            windfallAmount = raw.windfallAmount.coerceAtLeast(0.0),
        )
    }

    fun simulate(
        rawInput: SimulationInput,
        baseCalendarYear: Int = Year.now().value,
    ): SimulationResult {
        val startNs = System.nanoTime()
        val input = normalize(rawInput)

        val grossReal = (1.0 + input.expectedNominalReturnPct / 100.0) /
            (1.0 + input.inflationPct / 100.0) - 1.0
        val netRealRate = grossReal - (input.expenseRatioPct + input.taxDragPct) / 100.0
        val swrFraction = input.safeWithdrawalRatePct / 100.0
        val annualPension = input.pensionMonthlyBenefit * MONTHS_PER_YEAR
        val pensionAppliesAtRetirement = input.pensionStartAge <= input.targetRetirementAge
        val netRetirementNeed = max(
            0.0,
            input.annualRetirementSpending - if (pensionAppliesAtRetirement) annualPension else 0.0,
        )
        val fullFireNumber = netRetirementNeed / swrFraction
        val baristaAnnualOffset = input.baristaMonthlyIncome * MONTHS_PER_YEAR
        val baristaNetNeed = max(0.0, netRetirementNeed - baristaAnnualOffset)
        val baristaFireNumber = baristaNetNeed / swrFraction

        val yearsToRetire = input.targetRetirementAge - input.currentAge
        val growthFactorToRetire = (1.0 + netRealRate).coerceAtLeast(0.25).pow(yearsToRetire.toDouble())
        val coastFireTargetToday = if (growthFactorToRetire > 0.0) {
            fullFireNumber / growthFactorToRetire
        } else {
            fullFireNumber
        }
        val coastProgressPct = if (coastFireTargetToday <= 0.0) {
            100.0
        } else {
            (input.currentPortfolio / coastFireTargetToday * 100.0).coerceIn(0.0, 999.0)
        }
        val alreadyCoastFire = input.currentPortfolio >= coastFireTargetToday

        val freedomAge = computeFreedomAge(input, netRealRate, fullFireNumber, baristaFireNumber)
        val freedomYear = baseCalendarYear + (freedomAge - input.currentAge)

        val totalYears = input.lifeExpectancyAge - input.currentAge
        val mcWithCrash = MonteCarloEngine.run(input, netRealRate, freedomAge, applyCrash = true)
        val mcWithoutCrash = if (input.crashDepthPct > 0.0) {
            MonteCarloEngine.run(input, netRealRate, freedomAge, applyCrash = false)
        } else {
            mcWithCrash
        }
        val yearlyPoints = buildYearlyPoints(
            YearlyBuildContext(
                input = input,
                baseCalendarYear = baseCalendarYear,
                totalYears = totalYears,
                targets = FireTargets(
                    netRealRate = netRealRate,
                    fullFireNumber = fullFireNumber,
                    baristaFireNumber = baristaFireNumber,
                    freedomAge = freedomAge,
                ),
                mc = mcWithCrash,
            ),
        )
        val retirementIndex = (input.targetRetirementAge - input.currentAge).coerceIn(0, totalYears)
        val medianAtRetirement = yearlyPoints[retirementIndex].p50Real
        val safeMonthlyDraw = (
            medianAtRetirement * swrFraction +
                if (pensionAppliesAtRetirement) annualPension else 0.0
            ) / MONTHS_PER_YEAR

        return SimulationResult(
            input = input,
            realReturnPct = netRealRate * 100.0,
            fullFireNumber = fullFireNumber,
            coastFireTargetToday = coastFireTargetToday,
            coastProgressPct = coastProgressPct,
            coastFreedomAge = freedomAge,
            coastFreedomYear = freedomYear,
            alreadyCoastFire = alreadyCoastFire,
            baristaFireNumber = baristaFireNumber,
            safeMonthlyDrawAtRetirement = safeMonthlyDraw,
            survivalOddsPct = mcWithCrash.survivalOddsPct,
            baselineSurvivalOddsNoCrashPct = mcWithoutCrash.survivalOddsPct,
            medianTerminalWealth = mcWithCrash.bands.p50[totalYears],
            p10TerminalWealth = mcWithCrash.bands.p10[totalYears],
            guardrailAdjustmentsCount = mcWithCrash.medianGuardrailCount,
            yearlyPoints = yearlyPoints,
            computeTimeMicros = max(1L, (System.nanoTime() - startNs) / 1_000L),
        )
    }

    private fun computeFreedomAge(
        input: SimulationInput,
        netRealRate: Double,
        fullFireNumber: Double,
        baristaFireNumber: Double,
    ): Int {
        var balance = input.currentPortfolio
        val annualContrib = input.monthlyContribution * MONTHS_PER_YEAR
        for (age in input.currentAge..input.targetRetirementAge) {
            val yearsRemaining = input.targetRetirementAge - age
            val targetAtAge = when (input.fireMode) {
                FireMode.COAST -> {
                    val factor = (1.0 + netRealRate).coerceAtLeast(0.25).pow(yearsRemaining.toDouble())
                    fullFireNumber / factor
                }
                FireMode.BARISTA -> {
                    val factor = (1.0 + netRealRate).coerceAtLeast(0.25).pow(yearsRemaining.toDouble())
                    baristaFireNumber / factor
                }
                FireMode.FULL_FIRE -> fullFireNumber
            }
            if (balance >= targetAtAge) {
                return age
            }
            val windfall = if (age == input.windfallAge) input.windfallAmount else 0.0
            balance = balance * (1.0 + netRealRate) + annualContrib + windfall
        }
        return input.targetRetirementAge
    }

    private class FireTargets(
        val netRealRate: Double,
        val fullFireNumber: Double,
        val baristaFireNumber: Double,
        val freedomAge: Int,
    )

    private class YearlyBuildContext(
        val input: SimulationInput,
        val baseCalendarYear: Int,
        val totalYears: Int,
        val targets: FireTargets,
        val mc: MonteCarloSummary,
    )

    private fun buildYearlyPoints(ctx: YearlyBuildContext): List<YearlyProjectionPoint> {
        val input = ctx.input
        val targets = ctx.targets
        val mc = ctx.mc
        val list = ArrayList<YearlyProjectionPoint>(ctx.totalYears + 1)
        val feeRate = (input.expenseRatioPct + input.taxDragPct) / 100.0
        for (step in 0..ctx.totalYears) {
            val age = input.currentAge + step
            val yearsToRetire = max(0, input.targetRetirementAge - age)
            val discountFactor = (1.0 + targets.netRealRate).coerceAtLeast(0.25).pow(yearsToRetire.toDouble())
            val coastCurve = targets.fullFireNumber / discountFactor
            val baristaCurve = targets.baristaFireNumber / discountFactor
            val guaranteed = guaranteedIncomeForAge(input, targets.freedomAge, age)
            val draw = when {
                age >= input.targetRetirementAge -> mc.medianDraws[step]
                input.fireMode == FireMode.BARISTA && age >= targets.freedomAge ->
                    max(0.0, input.annualRetirementSpending * 0.65 - guaranteed)
                else -> 0.0
            }
            val isCrash = age == input.crashAge && input.crashDepthPct > 0.0
            list.add(
                YearlyProjectionPoint(
                    age = age,
                    calendarYear = ctx.baseCalendarYear + step,
                    p10Real = mc.bands.p10[step],
                    p25Real = mc.bands.p25[step],
                    p50Real = mc.bands.p50[step],
                    p75Real = mc.bands.p75[step],
                    p90Real = mc.bands.p90[step],
                    coastCurveReal = coastCurve,
                    baristaCurveReal = baristaCurve,
                    annualDrawReal = draw,
                    guaranteedIncomeReal = guaranteed,
                    taxAndFeeDragReal = mc.bands.p50[step] * feeRate,
                    guardrailStatus = if (isCrash) "CRASH_SHOCK" else mc.modalStatus[step],
                    isCrashYear = isCrash,
                ),
            )
        }
        return list
    }

    internal fun guaranteedIncomeForAge(input: SimulationInput, freedomAge: Int, age: Int): Double {
        val pension = if (age >= input.pensionStartAge) {
            input.pensionMonthlyBenefit * MONTHS_PER_YEAR
        } else {
            0.0
        }
        val baristaBridge = if (
            input.fireMode == FireMode.BARISTA &&
            age in freedomAge until min(input.lifeExpectancyAge, freedomAge + input.baristaYearsAfterCoast)
        ) {
            input.baristaMonthlyIncome * MONTHS_PER_YEAR
        } else {
            0.0
        }
        return pension + baristaBridge
    }
}

private object MonteCarloEngine {
    private const val MONTE_CARLO_PATHS = 1_000
    private const val MONTHS_PER_YEAR = 12.0

    fun run(
        input: SimulationInput,
        netRealRate: Double,
        freedomAge: Int,
        applyCrash: Boolean,
    ): MonteCarloSummary {
        val totalYears = input.lifeExpectancyAge - input.currentAge
        val buffers = MonteCarloBuffers(totalYears)
        val rng = XorShift64Star(
            input.seed xor (input.crashAge.toLong() shl 16) xor input.fireMode.ordinal.toLong(),
        )
        val ctx = MonteCarloContext(
            input = input,
            netRealRate = netRealRate,
            freedomAge = freedomAge,
            applyCrash = applyCrash,
            totalYears = totalYears,
        )

        var survivingPaths = 0
        var totalGuardrailEvents = 0
        for (p in 0 until MONTE_CARLO_PATHS) {
            val outcome = simulateSinglePath(p, ctx, rng, buffers)
            if (outcome.survived) survivingPaths++
            totalGuardrailEvents += outcome.guardrailEvents
        }

        return aggregateMonteCarloSummary(totalYears, buffers, survivingPaths, totalGuardrailEvents)
    }

    private fun simulateSinglePath(
        pathIndex: Int,
        ctx: MonteCarloContext,
        rng: XorShift64Star,
        buffers: MonteCarloBuffers,
    ): PathOutcome {
        val input = ctx.input
        val state = PathState(
            balance = input.currentPortfolio,
            adjustedSpending = input.annualRetirementSpending,
        )

        for (step in 0..ctx.totalYears) {
            val age = input.currentAge + step
            buffers.pathValues[step][pathIndex] = state.balance
            if (step == ctx.totalYears) {
                return PathOutcome(survived = state.balance > 0.0, guardrailEvents = state.guardrailEvents)
            }
            val market = StepMarketInputs(
                age = age,
                guaranteed = RetirementSimulator.guaranteedIncomeForAge(input, ctx.freedomAge, age),
                sampledReturn = sampleYearReturn(ctx, step, rng),
                windfall = if (age == input.windfallAge) input.windfallAmount else 0.0,
            )

            val stepResult = if (age < input.targetRetirementAge) {
                advanceAccumulationYear(state, ctx, market)
            } else {
                advanceRetirementYear(state, ctx, market)
            }

            buffers.drawValues[step][pathIndex] = stepResult.actualDraw
            buffers.statusCounts[step][stepResult.statusCode]++
            state.lastReturnPositive = market.sampledReturn >= 0.0
        }
        return PathOutcome(survived = state.balance > 0.0, guardrailEvents = state.guardrailEvents)
    }

    private fun advanceAccumulationYear(
        state: PathState,
        ctx: MonteCarloContext,
        market: StepMarketInputs,
    ): YearStepResult {
        val input = ctx.input
        val contributes = input.fireMode == FireMode.FULL_FIRE || market.age < ctx.freedomAge
        val contrib = if (contributes) ctx.annualContrib else 0.0
        val bridgeDraw = if (input.fireMode == FireMode.BARISTA && market.age >= ctx.freedomAge) {
            max(0.0, input.annualRetirementSpending * 0.65 - market.guaranteed)
        } else {
            0.0
        }
        val actualDraw = min(state.balance, bridgeDraw)
        val nextBase = state.balance - actualDraw + contrib + market.windfall
        state.balance = max(0.0, nextBase * (1.0 + market.sampledReturn))
        return YearStepResult(actualDraw = actualDraw, statusCode = 0)
    }

    private fun advanceRetirementYear(
        state: PathState,
        ctx: MonteCarloContext,
        market: StepMarketInputs,
    ): YearStepResult {
        var statusCode = 0
        val targetDraw = max(0.0, state.adjustedSpending - market.guaranteed)
        if (ctx.input.guardrailsEnabled && state.balance > 0.0) {
            val currentRate = targetDraw / state.balance
            if (currentRate > ctx.upperBand && !state.lastReturnPositive) {
                state.adjustedSpending *= (1.0 - ctx.stepFactor)
                state.guardrailEvents++
                statusCode = 1
            } else if (currentRate < ctx.lowerBand && state.lastReturnPositive) {
                state.adjustedSpending *= (1.0 + ctx.stepFactor)
                state.guardrailEvents++
                statusCode = 2
            }
        }
        val finalTargetDraw = max(0.0, state.adjustedSpending - market.guaranteed)
        val actualDraw = min(state.balance, finalTargetDraw)
        state.balance = max(0.0, (state.balance - actualDraw + market.windfall) * (1.0 + market.sampledReturn))
        if (state.balance <= 0.0) statusCode = 3
        return YearStepResult(actualDraw = actualDraw, statusCode = statusCode)
    }

    private fun sampleYearReturn(ctx: MonteCarloContext, step: Int, rng: XorShift64Star): Double {
        val inCrashWindow = ctx.applyCrash &&
            ctx.input.crashDepthPct > 0.0 &&
            step in ctx.crashStep until (ctx.crashStep + ctx.recoveryYears)
        return if (inCrashWindow) {
            ctx.crashPenaltyPerYear + rng.nextGaussian() * (ctx.sigma * 0.35)
        } else {
            ctx.netRealRate + rng.nextGaussian() * ctx.sigma
        }.coerceIn(-0.65, 0.75)
    }

    private fun aggregateMonteCarloSummary(
        totalYears: Int,
        buffers: MonteCarloBuffers,
        survivingPaths: Int,
        totalGuardrailEvents: Int,
    ): MonteCarloSummary {
        val p10 = DoubleArray(totalYears + 1)
        val p25 = DoubleArray(totalYears + 1)
        val p50 = DoubleArray(totalYears + 1)
        val p75 = DoubleArray(totalYears + 1)
        val p90 = DoubleArray(totalYears + 1)
        val medianDraws = DoubleArray(totalYears + 1)
        val modalStatus = Array(totalYears + 1) { "NORMAL" }

        for (step in 0..totalYears) {
            val col = buffers.pathValues[step]
            col.sort()
            p10[step] = percentileSorted(col, 0.10)
            p25[step] = percentileSorted(col, 0.25)
            p50[step] = percentileSorted(col, 0.50)
            p75[step] = percentileSorted(col, 0.75)
            p90[step] = percentileSorted(col, 0.90)

            val draws = buffers.drawValues[step]
            draws.sort()
            medianDraws[step] = percentileSorted(draws, 0.50)

            val counts = buffers.statusCounts[step]
            val bestIdx = counts.indices.maxByOrNull { counts[it] } ?: 0
            modalStatus[step] = when (bestIdx) {
                1 -> "CUT_-10%"
                2 -> "RAISE_+10%"
                3 -> "DEPLETED"
                else -> "NORMAL"
            }
        }

        return MonteCarloSummary(
            bands = PercentileBands(p10 = p10, p25 = p25, p50 = p50, p75 = p75, p90 = p90),
            medianDraws = medianDraws,
            modalStatus = modalStatus,
            survivalOddsPct = survivingPaths.toDouble() / MONTE_CARLO_PATHS.toDouble() * 100.0,
            medianGuardrailCount = (totalGuardrailEvents.toDouble() / MONTE_CARLO_PATHS.toDouble()).toInt(),
        )
    }

    private fun percentileSorted(sorted: DoubleArray, fraction: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val idx = (fraction * (sorted.size - 1)).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[idx]
    }

    private data class PathOutcome(val survived: Boolean, val guardrailEvents: Int)

    private data class YearStepResult(val actualDraw: Double, val statusCode: Int)

    private class StepMarketInputs(
        val age: Int,
        val guaranteed: Double,
        val sampledReturn: Double,
        val windfall: Double,
    )

    private class PathState(
        var balance: Double,
        var adjustedSpending: Double,
        var lastReturnPositive: Boolean = true,
        var guardrailEvents: Int = 0,
    )

    private class MonteCarloBuffers(totalYears: Int) {
        val pathValues = Array(totalYears + 1) { DoubleArray(MONTE_CARLO_PATHS) }
        val drawValues = Array(totalYears + 1) { DoubleArray(MONTE_CARLO_PATHS) }
        val statusCounts = Array(totalYears + 1) { IntArray(4) }
    }

    private class MonteCarloContext(
        val input: SimulationInput,
        val netRealRate: Double,
        val freedomAge: Int,
        val applyCrash: Boolean,
        val totalYears: Int,
    ) {
        val sigma = input.volatilityStdDevPct / 100.0
        val annualContrib = input.monthlyContribution * MONTHS_PER_YEAR
        private val initialSwr = input.safeWithdrawalRatePct / 100.0
        val upperBand = initialSwr * (1.0 + input.guardrailBandPct / 100.0)
        val lowerBand = initialSwr * (1.0 - input.guardrailBandPct / 100.0)
        val stepFactor = input.guardrailStepPct / 100.0
        val crashStep = input.crashAge - input.currentAge
        val recoveryYears = input.crashRecoveryYears
        val crashPenaltyPerYear = if (applyCrash && input.crashDepthPct > 0.0) {
            val totalRemaining = (1.0 - input.crashDepthPct / 100.0).coerceIn(0.15, 1.0)
            totalRemaining.pow(1.0 / recoveryYears.toDouble()) - 1.0
        } else {
            0.0
        }
    }

    private class XorShift64Star(seed: Long) {
        private var state = if (seed == 0L) 0x9E3779B97F4A7C15UL.toLong() else seed
        private var hasSpare = false
        private var spare = 0.0

        fun nextUniform(): Double {
            var x = state
            x = x xor (x ushr 12)
            x = x xor (x shl 25)
            x = x xor (x ushr 27)
            state = x
            val raw = (x * 0x2545F4914F6CDD1DL) ushr 11
            return (raw.toDouble() / (1L shl 53).toDouble()).coerceIn(1e-12, 1.0 - 1e-12)
        }

        fun nextGaussian(): Double {
            if (hasSpare) {
                hasSpare = false
                return spare
            }
            val u1 = nextUniform()
            val u2 = nextUniform()
            val mag = sqrt(-2.0 * ln(u1))
            val angle = 2.0 * Math.PI * u2
            spare = mag * cos(angle)
            hasSpare = true
            return mag * kotlin.math.sin(angle)
        }
    }
}

private class PercentileBands(
    val p10: DoubleArray,
    val p25: DoubleArray,
    val p50: DoubleArray,
    val p75: DoubleArray,
    val p90: DoubleArray,
)

private class MonteCarloSummary(
    val bands: PercentileBands,
    val medianDraws: DoubleArray,
    val modalStatus: Array<String>,
    val survivalOddsPct: Double,
    val medianGuardrailCount: Int,
)
