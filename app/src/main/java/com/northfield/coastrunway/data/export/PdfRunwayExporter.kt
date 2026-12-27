package com.northfield.coastrunway.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.northfield.coastrunway.domain.SimulationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object PdfRunwayExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 42f

    suspend fun writeRunwayReportPdf(
        context: Context,
        result: SimulationResult,
    ): File = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeSlug = result.input.name.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "scenario" }
        val outFile = File(exportDir, "coastrunway-$safeSlug-report.pdf")

        val pdf = PdfDocument()
        try {
            renderSummaryPage(pdf, result)
            renderSchedulePage(pdf, result)
            FileOutputStream(outFile).use { stream ->
                pdf.writeTo(stream)
            }
        } finally {
            pdf.close()
        }
        outFile
    }

    private fun renderSummaryPage(pdf: PdfDocument, result: SimulationResult) {
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(27, 107, 74)
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(68, 81, 75)
            textSize = 11f
            typeface = Typeface.SANS_SERIF
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 26, 23)
            textSize = 12f
            typeface = Typeface.MONOSPACE
        }
        val rulePaint = Paint().apply {
            color = Color.rgb(199, 208, 203)
            strokeWidth = 1.5f
        }

        var y = 60f
        canvas.drawText("CoastRunway · Actuarial Retirement Runway", MARGIN_X, y, headerPaint)
        y += 22f
        val guardText = if (result.input.guardrailsEnabled) "Guyton-Klinger ON" else "Fixed SWR"
        canvas.drawText(
            "Scenario: ${result.input.name} | Mode: ${result.input.fireMode.name} | $guardText",
            MARGIN_X,
            y,
            subtitlePaint,
        )
        y += 14f
        canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, rulePaint)
        y += 28f

        val lines = listOf(
            String.format(Locale.US, "Coast-FIRE Progress       : %.1f%%", result.coastProgressPct),
            String.format(Locale.US, "Coast-FIRE Target Today   : $%,.0f", result.coastFireTargetToday),
            String.format(Locale.US, "Full FIRE Number          : $%,.0f", result.fullFireNumber),
            String.format(
                Locale.US,
                "Freedom Age / Year        : Age %d (%d)",
                result.coastFreedomAge,
                result.coastFreedomYear,
            ),
            String.format(Locale.US, "Safe Monthly Draw         : $%,.0f / mo", result.safeMonthlyDrawAtRetirement),
            String.format(
                Locale.US,
                "1,000-Path Survival Odds  : %.1f%% (No Crash: %.1f%%)",
                result.survivalOddsPct,
                result.baselineSurvivalOddsNoCrashPct,
            ),
            String.format(
                Locale.US,
                "Crash Stress Marker       : Age %d (-%.0f%% / %d yr)",
                result.input.crashAge,
                result.input.crashDepthPct,
                result.input.crashRecoveryYears,
            ),
            String.format(Locale.US, "Real Return (Net)         : %.2f%% / yr", result.realReturnPct),
            String.format(Locale.US, "Median Terminal Wealth    : $%,.0f", result.medianTerminalWealth),
            String.format(Locale.US, "P10 Adverse Terminal      : $%,.0f", result.p10TerminalWealth),
        )
        lines.forEach { line ->
            canvas.drawText(line, MARGIN_X, y, bodyPaint)
            y += 24f
        }

        pdf.finishPage(page)
    }

    private fun renderSchedulePage(pdf: PdfDocument, result: SimulationResult) {
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create())
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(27, 107, 74)
            textSize = 16f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(19, 26, 23)
            textSize = 10f
            typeface = Typeface.MONOSPACE
        }

        var y = 56f
        canvas.drawText("Year-by-Year Sequence & Guardrail Ledger", MARGIN_X, y, titlePaint)
        y += 24f
        canvas.drawText("Age  Year   P10 Real     P50 Median   P90 Real     Draw/Yr    Status", MARGIN_X, y, monoPaint)
        y += 16f

        val sampled = result.yearlyPoints.filterIndexed { index, pt ->
            index % 2 == 0 || pt.isCrashYear || pt.age == result.input.targetRetirementAge
        }.take(36)

        sampled.forEach { pt ->
            val row = String.format(
                Locale.US,
                "%3d  %4d   $%9.0f  $%10.0f  $%10.0f  $%8.0f  %s",
                pt.age,
                pt.calendarYear,
                pt.p10Real,
                pt.p50Real,
                pt.p90Real,
                pt.annualDrawReal,
                pt.guardrailStatus,
            )
            canvas.drawText(row, MARGIN_X, y, monoPaint)
            y += 18f
        }

        pdf.finishPage(page)
    }
}
