package com.gymprogression.recorder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymprogression.recorder.data.model.ChartPoint
import com.gymprogression.recorder.ui.formatShortDay
import java.time.LocalDate

/** One line on a chart. Values must already be in the unit shown on the axis. */
data class ChartSeries(
    val points: List<ChartPoint>,
    val color: Color,
    val showLine: Boolean = true,
    val showDots: Boolean = true,
    val strokeWidth: Dp = 2.5.dp,
)

/**
 * A simple line chart drawn with Canvas: three labelled gridlines on the left, the first and
 * last date along the bottom, and one or more series. [startDay] and [endDay] fix the x axis to
 * the chosen timeline; when [startDay] is null the axis starts at the first point.
 *
 * When [formatReadout] is given, the first series' points can be tapped: the nearest one is
 * ringed and described above the chart. The latest point is selected to begin with.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    formatY: (Double) -> String,
    description: String,
    modifier: Modifier = Modifier,
    startDay: Long? = null,
    endDay: Long = LocalDate.now().toEpochDay(),
    height: Dp = 220.dp,
    formatReadout: ((ChartPoint) -> String)? = null,
) {
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = TextStyle(fontSize = 11.sp, color = labelColor)

    val all = series.flatMap { it.points }
    if (all.isEmpty()) return

    val tappable = remember(series) { series.first().points.sortedBy { it.epochDay } }
    var selected by remember(tappable) { mutableStateOf(tappable.lastOrNull()) }
    // The x axis mapping from the last draw, so a tap can find the nearest point: left, width, xMin, xMax.
    val xAxis = remember { FloatArray(4) }

    Column(modifier) {
        if (formatReadout != null) {
            selected?.let { point ->
                Text(
                    formatReadout(point),
                    style = MaterialTheme.typography.bodyMedium,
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
                        Modifier.pointerInput(tappable) {
                            detectTapGestures { tap ->
                                val (left, width, min, max) = xAxis
                                if (width <= 0f) return@detectTapGestures
                                selected = tappable.minByOrNull { p ->
                                    kotlin.math.abs(left + (p.epochDay - min) / (max - min) * width - tap.x)
                                } ?: selected
                            }
                        }
                    },
                ),
        ) {
            var xMin = startDay ?: all.minOf { it.epochDay }
            var xMax = maxOf(endDay, all.maxOf { it.epochDay })
            if (xMax == xMin) {
                xMin -= 1
                xMax += 1
            }
            var yMin = all.minOf { it.value }
            var yMax = all.maxOf { it.value }
            val pad = if (yMax == yMin) maxOf(kotlin.math.abs(yMax) * 0.05, 1.0) else (yMax - yMin) * 0.1
            yMin -= pad
            yMax += pad

            val yLabels = listOf(yMax, (yMax + yMin) / 2, yMin).map { formatY(it) }
            val leftGutter = yLabels.maxOf { measurer.measure(it, labelStyle).size.width } + 8.dp.toPx()
            val bottomGutter = measurer.measure("Dec 31", labelStyle).size.height + 6.dp.toPx()
            val top = 6.dp.toPx()
            val plotW = size.width - leftGutter - 4.dp.toPx()
            val plotH = size.height - bottomGutter - top

            xAxis[0] = leftGutter
            xAxis[1] = plotW
            xAxis[2] = xMin.toFloat()
            xAxis[3] = xMax.toFloat()

            fun x(day: Long) = leftGutter + (day - xMin).toFloat() / (xMax - xMin) * plotW
            fun y(v: Double) = top + ((yMax - v) / (yMax - yMin)).toFloat() * plotH

            // Gridlines and y labels.
            listOf(yMax, (yMax + yMin) / 2, yMin).forEachIndexed { i, v ->
                val gy = y(v)
                drawLine(gridColor, Offset(leftGutter, gy), Offset(leftGutter + plotW, gy), strokeWidth = 1.dp.toPx())
                val layout = measurer.measure(yLabels[i], labelStyle)
                drawText(layout, topLeft = Offset(0f, (gy - layout.size.height / 2f).coerceIn(0f, size.height - layout.size.height)))
            }

            // Date labels at both ends.
            val startLabel = measurer.measure(formatShortDay(LocalDate.ofEpochDay(xMin)), labelStyle)
            val endLabel = measurer.measure(formatShortDay(LocalDate.ofEpochDay(xMax)), labelStyle)
            drawText(startLabel, topLeft = Offset(leftGutter, size.height - startLabel.size.height))
            drawText(endLabel, topLeft = Offset(leftGutter + plotW - endLabel.size.width, size.height - endLabel.size.height))

            series.forEach { s ->
                val pts = s.points.sortedBy { it.epochDay }.filter { it.epochDay in xMin..xMax }
                if (pts.isEmpty()) return@forEach
                if (s.showLine && pts.size > 1) {
                    val path = Path().apply {
                        moveTo(x(pts.first().epochDay), y(pts.first().value))
                        pts.drop(1).forEach { lineTo(x(it.epochDay), y(it.value)) }
                    }
                    drawPath(path, s.color, style = Stroke(s.strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                if (s.showDots || pts.size == 1) {
                    val r = if (pts.size > 60) 2.dp.toPx() else 3.5.dp.toPx()
                    pts.forEach { drawCircle(s.color, radius = r, center = Offset(x(it.epochDay), y(it.value))) }
                }
            }

            // Ring the selected point.
            val point = selected
            if (formatReadout != null && point != null && point.epochDay in xMin..xMax) {
                val center = Offset(x(point.epochDay), y(point.value))
                val ringColor = series.first().color.copy(alpha = 1f)
                drawLine(gridColor, Offset(center.x, top), Offset(center.x, top + plotH), strokeWidth = 1.dp.toPx())
                drawCircle(ringColor, radius = 6.dp.toPx(), center = center, style = Stroke(2.dp.toPx()))
            }
        }
    }
}

/** A tiny line with no axes, for summary cards. */
@Composable
fun Sparkline(points: List<ChartPoint>, color: Color, modifier: Modifier = Modifier) {
    if (points.size < 2) return
    Canvas(modifier) {
        val xMin = points.minOf { it.epochDay }
        val xMax = maxOf(points.maxOf { it.epochDay }, xMin + 1)
        val yMin = points.minOf { it.value }
        val yMax = points.maxOf { it.value }.let { if (it == yMin) yMin + 1 else it }
        val inset = 2.dp.toPx()
        fun x(d: Long) = inset + (d - xMin).toFloat() / (xMax - xMin) * (size.width - 2 * inset)
        fun y(v: Double) = inset + ((yMax - v) / (yMax - yMin)).toFloat() * (size.height - 2 * inset)
        val sorted = points.sortedBy { it.epochDay }
        val path = Path().apply {
            moveTo(x(sorted.first().epochDay), y(sorted.first().value))
            sorted.drop(1).forEach { lineTo(x(it.epochDay), y(it.value)) }
        }
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
