package com.gymprogression.recorder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymprogression.recorder.data.model.ChartPoint
import com.gymprogression.recorder.data.model.Period
import com.gymprogression.recorder.ui.formatShortDay
import java.time.LocalDate
import kotlin.math.abs

/**
 * One period (or exercise) on a comparison chart. Days are placed by how far into [period] they
 * are, so two periods can share a chart. [dots] can be tapped; [line] is what gets joined up.
 */
data class PeriodLine(
    val label: String,
    val period: Period,
    val dots: List<ChartPoint>,
    val color: Color,
    val line: List<ChartPoint> = dots,
    /** Dashed as well as coloured, so the lines can be told apart without colour. */
    val dashed: Boolean = false,
) {
    val isEmpty: Boolean get() = dots.isEmpty() && line.isEmpty()
}

enum class ChartView(val label: String) { SIDE_BY_SIDE("Side by side"), OVERLAY("Overlay") }

/** Two lines next to each other on the same scale, or sharing one chart. */
@Composable
fun PeriodCharts(
    first: PeriodLine,
    second: PeriodLine,
    view: ChartView,
    formatY: (Double) -> String,
    formatReadout: (ChartPoint) -> String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val range = valueRange(listOf(first, second))
    if (view == ChartView.OVERLAY) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PeriodLegend(listOf(first, second))
            PeriodChart(listOf(first, second), range, formatY, description, formatReadout = formatReadout)
        }
        return
    }
    val each: @Composable (PeriodLine, Modifier) -> Unit = { line, lineModifier ->
        Column(lineModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PeriodLegend(listOf(line))
            PeriodChart(listOf(line), range, formatY, description, formatReadout = formatReadout)
        }
    }
    if (LocalDensity.current.fontScale > LARGE_TEXT) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            each(first, Modifier)
            each(second, Modifier)
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            each(first, Modifier.weight(1f))
            each(second, Modifier.weight(1f))
        }
    }
}

/** The lowest and highest value to draw, with some room around them. */
fun valueRange(lines: List<PeriodLine>): ClosedFloatingPointRange<Double> {
    val values = lines.flatMap { it.dots + it.line }.map { it.value }
    val low = values.minOrNull() ?: 0.0
    val high = values.maxOrNull() ?: 0.0
    val pad = if (high == low) maxOf(abs(high) * 0.05, 1.0) else (high - low) * 0.1
    return (low - pad)..(high + pad)
}

@Composable
fun PeriodChart(
    lines: List<PeriodLine>,
    range: ClosedFloatingPointRange<Double>,
    formatY: (Double) -> String,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    formatReadout: ((ChartPoint) -> String)? = null,
) {
    val measurer = rememberTextMeasurer()
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lastOffset = maxOf(lines.maxOf { it.period.days } - 1, 1L)

    // Each tappable point with the line it is on. The latest one is picked to begin with.
    val tappable = remember(lines) { lines.flatMap { line -> line.dots.map { line to it } } }
    var picked by remember(tappable) { mutableStateOf(tappable.lastOrNull()) }
    // Left edge and width of the plot from the last draw, to turn a tap into a day.
    val plot = remember { FloatArray(2) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (formatReadout != null) {
            picked?.let { (line, point) ->
                val text = formatReadout(point)
                Text(
                    if (lines.size > 1) "${line.label}: $text" else text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = description }
                .then(
                    if (formatReadout == null) {
                        Modifier
                    } else {
                        Modifier.pointerInput(tappable, lastOffset) {
                            detectTapGestures { tap ->
                                val (left, width) = plot
                                if (width <= 0f) return@detectTapGestures
                                val low = range.start
                                val span = range.endInclusive - low
                                picked = tappable.minByOrNull { (line, point) ->
                                    val dx = left + (point.epochDay - line.period.startDay).toFloat() / lastOffset * width - tap.x
                                    val dy = ((range.endInclusive - point.value) / span).toFloat() * size.height - tap.y
                                    // The day matters most; height only settles which line was meant.
                                    abs(dx) + abs(dy) * 0.1f
                                } ?: picked
                            }
                        }
                    },
                ),
        ) {
            val low = range.start
            val high = range.endInclusive
            val ticks = listOf(high, (high + low) / 2, low).map { it to measurer.measure(formatY(it), labelStyle) }
            val left = ticks.maxOf { it.second.size.width } + 8.dp.toPx()
            val oneLine = lines.singleOrNull()
            // Real dates for one period; for two, only the day number means the same thing.
            val startLabel = oneLine?.let { formatShortDay(LocalDate.ofEpochDay(it.period.startDay)) } ?: "Day 1"
            val endLabel = oneLine?.let { formatShortDay(LocalDate.ofEpochDay(it.period.endDay)) } ?: "Day ${lastOffset + 1}"
            val start = measurer.measure(startLabel, labelStyle)
            val end = measurer.measure(endLabel, labelStyle)
            val top = 8.dp.toPx()
            val plotW = size.width - left - 8.dp.toPx()
            val plotH = size.height - start.size.height - 8.dp.toPx() - top
            plot[0] = left
            plot[1] = plotW

            fun at(line: PeriodLine, point: ChartPoint) = Offset(
                left + (point.epochDay - line.period.startDay).toFloat() / lastOffset * plotW,
                top + ((high - point.value) / (high - low)).toFloat() * plotH,
            )

            ticks.forEachIndexed { i, (_, text) ->
                val y = top + plotH * i / 2f
                drawLine(gridColor, Offset(left, y), Offset(left + plotW, y), strokeWidth = 1.dp.toPx())
                drawText(text, topLeft = Offset(0f, (y - text.size.height / 2f).coerceAtLeast(0f)))
            }
            drawText(start, topLeft = Offset(left, size.height - start.size.height))
            // On a narrow chart with large text the two dates would collide, so keep the first only.
            val endX = left + plotW - end.size.width
            if (endX > left + start.size.width + 8.dp.toPx()) {
                drawText(end, topLeft = Offset(endX, size.height - end.size.height))
            }

            lines.forEach { line ->
                drawPeriodLine(line.line.sortedBy { it.epochDay }.map { at(line, it) }, line.color, line.dashed)
                val radius = if (line.dots.size > 60) 2.dp.toPx() else 3.5.dp.toPx()
                line.dots.forEach { drawCircle(line.color, radius, at(line, it)) }
            }
            if (formatReadout != null) {
                picked?.let { (line, point) ->
                    drawCircle(line.color, 7.dp.toPx(), at(line, point), style = Stroke(2.dp.toPx()))
                }
            }
        }
    }
}

private fun DrawScope.drawPeriodLine(points: List<Offset>, color: Color, dashed: Boolean) {
    if (points.size < 2) {
        points.forEach { drawCircle(color, 3.5.dp.toPx(), it) }
        return
    }
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())) else null
    drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash))
}

/** Names each line next to a sample of it. */
@Composable
fun PeriodLegend(lines: List<PeriodLine>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { LegendRow(it.label, it.color, it.dashed) }
    }
}

@Composable
fun LegendRow(text: String, color: Color, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(24.dp, 8.dp)) {
            val inset = 2.dp.toPx()
            val y = size.height / 2
            if (dashed) {
                drawLine(color, Offset(inset, y), Offset(9.dp.toPx(), y), 4.dp.toPx(), StrokeCap.Round)
                drawLine(color, Offset(15.dp.toPx(), y), Offset(size.width - inset, y), 4.dp.toPx(), StrokeCap.Round)
            } else {
                drawLine(color, Offset(inset, y), Offset(size.width - inset, y), 4.dp.toPx(), StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
