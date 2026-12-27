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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    var zoomFactor by remember { mutableFloatStateOf(1f) }
    var canvasWidthPx by remember { mutableFloatStateOf(1f) }
    var lastHapticAge by remember { mutableIntStateOf(result.input.crashAge) }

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
    val crashColor = CrashMarkerAmber
    val retireColor = MaterialTheme.colorScheme.onSurfaceVariant

    val chartDescription = String.format(
        Locale.US,
        "Sequence of returns fan chart. Survival odds %.1f percent. Crash marker at age %d.",
        result.survivalOddsPct,
        result.input.crashAge,
    )

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Peak ${formatCompactUsd(yPeak)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (zoomFactor > 1.05f) {
                    "Zoom ${String.format(Locale.US, "%.1fx", zoomFactor)} · Drag crash marker"
                } else {
                    "Drag or tap to move Crash Year (Age ${result.input.crashAge})"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(14.dp),
                )
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .onSizeChanged { canvasWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(visiblePoints.first().age, visiblePoints.last().age) {
                    detectTapGestures { offset ->
                        val age = xToAge(
                            x = offset.x,
                            width = canvasWidthPx,
                            startAge = visiblePoints.first().age,
                            endAge = visiblePoints.last().age,
                        ).coerceIn(minAge, maxAge)
                        if (age != lastHapticAge) {
                            lastHapticAge = age
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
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
                        if (age != lastHapticAge) {
                            lastHapticAge = age
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCrashAgeScrub(age)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) {
                            zoomFactor = (zoomFactor * zoom).coerceIn(1f, 2.8f)
                        }
                    }
                }
                .semantics { contentDescription = chartDescription }
                .testTag("sequence_fan_chart"),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                // Horizontal actuarial gridlines (25%, 50%, 75%)
                for (frac in listOf(0.25f, 0.5f, 0.75f)) {
                    val y = h * frac
                    drawLine(
                        color = gridColor.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val stepX = w / (visiblePoints.size - 1).coerceAtLeast(1)

                // P10..P90 outer confidence band
                val outerBand = buildBandPath(
                    points = visiblePoints,
                    stepX = stepX,
                    height = h,
                    yPeak = yPeak,
                    upperSelector = { it.p90Real },
                    lowerSelector = { it.p10Real },
                )
                drawPath(
                    path = outerBand,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.16f),
                            primaryColor.copy(alpha = 0.04f),
                        ),
                    ),
                )

                // P25..P75 inner confidence band
                val innerBand = buildBandPath(
                    points = visiblePoints,
                    stepX = stepX,
                    height = h,
                    yPeak = yPeak,
                    upperSelector = { it.p75Real },
                    lowerSelector = { it.p25Real },
                )
                drawPath(
                    path = innerBand,
                    color = primaryColor.copy(alpha = 0.22f),
                )

                // Coast-FIRE target curve (dashed tertiary line)
                val coastPath = buildLinePath(
                    points = visiblePoints,
                    stepX = stepX,
                    height = h,
                    yPeak = yPeak,
                    selector = { it.coastCurveReal },
                )
                drawPath(
                    path = coastPath,
                    color = coastLineColor,
                    style = Stroke(
                        width = 1.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    ),
                )

                // P50 Median trajectory (solid emerald stroke)
                val medianPath = buildLinePath(
                    points = visiblePoints,
                    stepX = stepX,
                    height = h,
                    yPeak = yPeak,
                    selector = { it.p50Real },
                )
                drawPath(
                    path = medianPath,
                    color = primaryColor,
                    style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round),
                )

                // Retirement Age dashed vertical marker
                val retireIdx = visiblePoints.indexOfFirst { it.age == result.input.targetRetirementAge }
                if (retireIdx >= 0) {
                    val rx = retireIdx * stepX
                    drawLine(
                        color = retireColor.copy(alpha = 0.6f),
                        start = Offset(rx, 0f),
                        end = Offset(rx, h),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                    )
                }

                // Draggable Bear-Market Crash Year marker
                val crashIdx = visiblePoints.indexOfFirst { it.age == result.input.crashAge }
                if (crashIdx >= 0) {
                    val cx = crashIdx * stepX
                    val cy = valueToY(visiblePoints[crashIdx].p50Real, h, yPeak)
                    drawLine(
                        color = crashColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, h),
                        strokeWidth = 2.4.dp.toPx(),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 8.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = crashColor,
                        radius = 6.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Age ${visiblePoints.first().age}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Retire ${result.input.targetRetirementAge} · Freedom ${result.coastFreedomAge}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Age ${visiblePoints.last().age}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun YearByYearLedgerView(
    result: SimulationResult,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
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
            Text("Age", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(38.dp))
            Text("P50 Real", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text("Coast Curve", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text("Draw/Yr", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.9f))
            Text("Status", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(74.dp))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(result.yearlyPoints, key = { it.age }) { pt ->
                val rowTint = if (pt.isCrashYear) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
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
                        modifier = Modifier.width(38.dp),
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
                        modifier = Modifier.weight(0.9f),
                    )
                    Text(
                        text = pt.guardrailStatus.take(9),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pt.isCrashYear) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(74.dp),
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
    stepX: Float,
    height: Float,
    yPeak: Double,
    selector: (YearlyProjectionPoint) -> Double,
): Path = Path().apply {
    points.forEachIndexed { idx, pt ->
        val x = idx * stepX
        val y = valueToY(selector(pt), height, yPeak)
        if (idx == 0) moveTo(x, y) else lineTo(x, y)
    }
}

private fun buildBandPath(
    points: List<YearlyProjectionPoint>,
    stepX: Float,
    height: Float,
    yPeak: Double,
    upperSelector: (YearlyProjectionPoint) -> Double,
    lowerSelector: (YearlyProjectionPoint) -> Double,
): Path = Path().apply {
    points.forEachIndexed { idx, pt ->
        val x = idx * stepX
        val y = valueToY(upperSelector(pt), height, yPeak)
        if (idx == 0) moveTo(x, y) else lineTo(x, y)
    }
    for (idx in points.indices.reversed()) {
        val x = idx * stepX
        val y = valueToY(lowerSelector(points[idx]), height, yPeak)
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
