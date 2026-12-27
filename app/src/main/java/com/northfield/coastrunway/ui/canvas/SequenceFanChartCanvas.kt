package com.northfield.coastrunway.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.coastrunway.R
import com.northfield.coastrunway.domain.SimulationResult
import com.northfield.coastrunway.domain.YearlyProjectionPoint
import com.northfield.coastrunway.ui.theme.CrashMarkerAmber
import com.northfield.coastrunway.ui.theme.TabularMetricStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun SequenceFanChartCanvas(
    result: SimulationResult,
    onCrashAgeScrub: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val points = result.yearlyPoints
    if (points.size < 2) return

    val haptics = LocalHapticFeedback.current
    var zoomFactor by rememberSaveable { mutableFloatStateOf(1f) }
    var canvasWidthPx by remember { mutableFloatStateOf(1f) }
    var lastHapticAge by rememberSaveable { mutableIntStateOf(result.input.crashAge) }

    val minAge = points.first().age
    val maxAge = points.last().age
    val visibleCount = ((points.size) / zoomFactor).roundToInt().coerceIn(8, points.size)
    val visiblePoints = remember(points, visibleCount, result.input.crashAge) {
        if (visibleCount >= points.size) {
            points
        } else {
            val crashIdx = (result.input.crashAge - minAge).coerceIn(0, points.lastIndex)
            val half = visibleCount / 2
            val start = (crashIdx - half).coerceIn(0, points.size - visibleCount)
            points.subList(start, start + visibleCount)
        }
    }

    val yPeak = remember(visiblePoints) {
        max(
            100_000.0,
            visiblePoints.maxOf { max(it.p90Real, it.coastCurveReal) } * 1.08,
        )
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val coastLineColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val retireColor = MaterialTheme.colorScheme.onSurfaceVariant

    val chartDescription = String.format(
        Locale.US,
        "Sequence of returns fan chart. Survival odds %.1f percent. Crash marker at age %d.",
        result.survivalOddsPct,
        result.input.crashAge,
    )

    Column(modifier = modifier) {
        FanChartTopHint(
            yPeak = yPeak,
            zoomFactor = zoomFactor,
            crashAge = result.input.crashAge,
        )

        FanChartCanvasBody(
            visiblePoints = visiblePoints,
            minAge = minAge,
            maxAge = maxAge,
            yPeak = yPeak,
            targetRetirementAge = result.input.targetRetirementAge,
            crashAge = result.input.crashAge,
            chartDescription = chartDescription,
            canvasWidthPx = canvasWidthPx,
            onCanvasWidthChanged = { canvasWidthPx = it },
            onZoomFactorChanged = { zoomFactor = (zoomFactor * it).coerceIn(1f, 2.8f) },
            onCrashAgeScrub = { age ->
                if (age != lastHapticAge) {
                    lastHapticAge = age
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onCrashAgeScrub(age)
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        FanChartAxisFooter(
            startAge = visiblePoints.first().age,
            endAge = visiblePoints.last().age,
            retireAge = result.input.targetRetirementAge,
            freedomAge = result.coastFreedomAge,
        )
    }
}

@Composable
private fun FanChartTopHint(
    yPeak: Double,
    zoomFactor: Float,
    crashAge: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.chart_peak_fmt, formatCompactUsd(yPeak)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (zoomFactor > 1.05f) {
                stringResource(R.string.chart_zoom_hint_fmt, String.format(Locale.US, "%.1fx", zoomFactor))
            } else {
                stringResource(R.string.chart_drag_hint_fmt, crashAge)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FanChartAxisFooter(
    startAge: Int,
    endAge: Int,
    retireAge: Int,
    freedomAge: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.chart_age_fmt, startAge),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.chart_retire_freedom_fmt, retireAge, freedomAge),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.chart_age_fmt, endAge),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FanChartCanvasBody(
    visiblePoints: List<YearlyProjectionPoint>,
    minAge: Int,
    maxAge: Int,
    yPeak: Double,
    targetRetirementAge: Int,
    crashAge: Int,
    chartDescription: String,
    canvasWidthPx: Float,
    onCanvasWidthChanged: (Float) -> Unit,
    onZoomFactorChanged: (Float) -> Unit,
    onCrashAgeScrub: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val coastLineColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val retireColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .heightIn(min = 160.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .onSizeChanged { onCanvasWidthChanged(it.width.toFloat().coerceAtLeast(1f)) }
            .pointerInput(visiblePoints.first().age, visiblePoints.last().age) {
                detectTapGestures { offset ->
                    val age = xToAge(
                        x = offset.x,
                        width = canvasWidthPx,
                        startAge = visiblePoints.first().age,
                        endAge = visiblePoints.last().age,
                    ).coerceIn(minAge, maxAge)
                    onCrashAgeScrub(age)
                }
            }
            .pointerInput(visiblePoints.first().age, visiblePoints.last().age) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val age = xToAge(
                        x = change.position.x,
                        width = canvasWidthPx,
                        startAge = visiblePoints.first().age,
                        endAge = visiblePoints.last().age,
                    ).coerceIn(minAge, maxAge)
                    onCrashAgeScrub(age)
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) onZoomFactorChanged(zoom)
                }
            }
            .semantics { contentDescription = chartDescription }
            .testTag("sequence_fan_chart"),
    ) {
        val palette = ChartPalette(
            primary = primaryColor,
            coastLine = coastLineColor,
            grid = gridColor,
            retire = retireColor,
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSequenceFanChart(
                visiblePoints = visiblePoints,
                yPeak = yPeak,
                targetRetirementAge = targetRetirementAge,
                crashAge = crashAge,
                palette = palette,
            )
        }
    }
}

private data class ChartPalette(
    val primary: Color,
    val coastLine: Color,
    val grid: Color,
    val retire: Color,
)

private data class ChartGeometry(
    val stepX: Float,
    val height: Float,
    val yPeak: Double,
)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSequenceFanChart(
    visiblePoints: List<YearlyProjectionPoint>,
    yPeak: Double,
    targetRetirementAge: Int,
    crashAge: Int,
    palette: ChartPalette,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    for (frac in listOf(0.25f, 0.5f, 0.75f)) {
        val y = h * frac
        drawLine(
            color = palette.grid.copy(alpha = 0.55f),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1.dp.toPx(),
        )
    }

    val geom = ChartGeometry(
        stepX = w / (visiblePoints.size - 1).coerceAtLeast(1),
        height = h,
        yPeak = yPeak,
    )
    val outerBand = buildBandPath(visiblePoints, geom, { it.p90Real }, { it.p10Real })
    drawPath(
        path = outerBand,
        brush = Brush.verticalGradient(
            colors = listOf(palette.primary.copy(alpha = 0.16f), palette.primary.copy(alpha = 0.04f)),
        ),
    )

    val innerBand = buildBandPath(visiblePoints, geom, { it.p75Real }, { it.p25Real })
    drawPath(path = innerBand, color = palette.primary.copy(alpha = 0.22f))

    val coastPath = buildLinePath(visiblePoints, geom) { it.coastCurveReal }
    drawPath(
        path = coastPath,
        color = palette.coastLine,
        style = Stroke(
            width = 1.8.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
        ),
    )

    val medianPath = buildLinePath(visiblePoints, geom) { it.p50Real }
    drawPath(
        path = medianPath,
        color = palette.primary,
        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round),
    )

    val retireIdx = visiblePoints.indexOfFirst { it.age == targetRetirementAge }
    if (retireIdx >= 0) {
        val rx = retireIdx * geom.stepX
        drawLine(
            color = palette.retire.copy(alpha = 0.6f),
            start = Offset(rx, 0f),
            end = Offset(rx, h),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
        )
    }

    val crashIdx = visiblePoints.indexOfFirst { it.age == crashAge }
    if (crashIdx >= 0) {
        val cx = crashIdx * geom.stepX
        val cy = valueToY(visiblePoints[crashIdx].p50Real, h, yPeak)
        drawLine(
            color = CrashMarkerAmber,
            start = Offset(cx, 0f),
            end = Offset(cx, h),
            strokeWidth = 2.4.dp.toPx(),
        )
        drawCircle(color = Color.White, radius = 8.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = CrashMarkerAmber, radius = 6.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
fun YearByYearLedgerView(
    result: SimulationResult,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 160.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(10.dp)
            .testTag("year_by_year_ledger"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
        ) {
            Text(
                text = stringResource(R.string.ledger_col_age),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(0.55f),
            )
            Text(
                text = stringResource(R.string.ledger_col_p50),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.ledger_col_coast_curve),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.ledger_col_draw_yr),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(0.85f),
            )
            Text(
                text = stringResource(R.string.ledger_col_status),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(0.95f),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(result.yearlyPoints, key = { it.age }) { pt ->
                val rowTint = if (pt.isCrashYear) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                } else {
                    Color.Transparent
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowTint)
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pt.age.toString(),
                        style = TabularMetricStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        modifier = Modifier.weight(0.55f),
                    )
                    Text(
                        text = formatCompactUsd(pt.p50Real),
                        style = TabularMetricStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            fontWeight = FontWeight.Medium,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatCompactUsd(pt.coastCurveReal),
                        style = TabularMetricStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (pt.annualDrawReal > 0) formatCompactUsd(pt.annualDrawReal) else "—",
                        style = TabularMetricStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        modifier = Modifier.weight(0.85f),
                    )
                    Text(
                        text = pt.guardrailStatus.replace("_", " "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pt.isCrashYear) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.95f),
                    )
                }
                Spacer(modifier = Modifier.height(1.dp))
            }
        }
    }
}

private fun xToAge(x: Float, width: Float, startAge: Int, endAge: Int): Int {
    val span = (endAge - startAge).coerceAtLeast(1)
    val fraction = (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f)
    return startAge + (fraction * span).roundToInt()
}

private fun valueToY(value: Double, height: Float, yPeak: Double): Float {
    val ratio = (value / yPeak).toFloat().coerceIn(0f, 1f)
    return height - ratio * height
}

private fun buildLinePath(
    points: List<YearlyProjectionPoint>,
    geom: ChartGeometry,
    selector: (YearlyProjectionPoint) -> Double,
): Path = Path().apply {
    points.forEachIndexed { idx, pt ->
        val x = idx * geom.stepX
        val y = valueToY(selector(pt), geom.height, geom.yPeak)
        if (idx == 0) moveTo(x, y) else lineTo(x, y)
    }
}

private fun buildBandPath(
    points: List<YearlyProjectionPoint>,
    geom: ChartGeometry,
    upperSelector: (YearlyProjectionPoint) -> Double,
    lowerSelector: (YearlyProjectionPoint) -> Double,
): Path = Path().apply {
    points.forEachIndexed { idx, pt ->
        val x = idx * geom.stepX
        val y = valueToY(upperSelector(pt), geom.height, geom.yPeak)
        if (idx == 0) moveTo(x, y) else lineTo(x, y)
    }
    for (idx in points.indices.reversed()) {
        val x = idx * geom.stepX
        val y = valueToY(lowerSelector(points[idx]), geom.height, geom.yPeak)
        lineTo(x, y)
    }
    close()
}

fun formatCompactUsd(amount: Double): String {
    val absVal = kotlin.math.abs(amount)
    val prefix = if (amount < 0) "-$" else "$"
    return when {
        absVal >= 1_000_000.0 -> String.format(Locale.US, "%s%.2fM", prefix, absVal / 1_000_000.0)
        absVal >= 1_000.0 -> String.format(Locale.US, "%s%.0fk", prefix, absVal / 1_000.0)
        else -> String.format(Locale.US, "%s%.0f", prefix, absVal)
    }
}
