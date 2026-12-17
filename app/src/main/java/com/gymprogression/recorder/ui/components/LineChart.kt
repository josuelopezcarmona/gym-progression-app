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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.gymprogression.recorder.data.model.ChartPoint
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatShortDay
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max

/**
 * A simple line chart drawn on a Canvas. [points] must be sorted by day and already in the unit
 * to show. The x axis runs from [firstDay] to [lastDay] so gaps between sessions show as real
 * time. Tap the chart to read the nearest point.
 */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    firstDay: Long,
    lastDay: Long,
    formatValue: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)
    val measurer = rememberTextMeasurer()
    // Defaults to the latest point, so the newest value is shown without tapping.
    var selected by remember(points) { mutableStateOf(points.lastIndex) }

    val (low, high) = remember(points) { yBounds(points.map { it.value }) }
    val daySpan = max(1L, lastDay - firstDay).toFloat()

    Column(modifier) {
        points.getOrNull(selected)?.let { point ->
            Text(
                "${formatValue(point.value)} · ${formatDay(LocalDate.ofEpochDay(point.epochDay))}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(200.dp)
                .pointerInput(points, firstDay, lastDay) {
                    detectTapGestures { tap ->
                        val leftPad = 48.dp.toPx()
                        val plotWidth = size.width - leftPad - 8.dp.toPx()
                        val nearest = points.indices.minByOrNull { i ->
                            val x = leftPad + plotWidth * ((points[i].epochDay - firstDay) / daySpan)
                            abs(x - tap.x)
                        }
                        if (nearest != null) selected = nearest
                    }
                },
        ) {
            val leftPad = 48.dp.toPx()
            val rightPad = 8.dp.toPx()
            val topPad = 8.dp.toPx()
            val bottomPad = 20.dp.toPx()
            val plotWidth = size.width - leftPad - rightPad
            val plotHeight = size.height - topPad - bottomPad

            fun xFor(day: Long) = leftPad + plotWidth * ((day - firstDay) / daySpan)
            fun yFor(value: Double) = topPad + plotHeight * (1f - ((value - low) / (high - low)).toFloat())

            // Three horizontal grid lines with their values.
            for (step in 0..2) {
                val value = low + (high - low) * step / 2.0
                val y = yFor(value)
                drawLine(
                    gridColor,
                    Offset(leftPad, y),
                    Offset(size.width - rightPad, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )
                val label = measurer.measure(formatValue(value), labelStyle)
                drawText(
                    label,
                    topLeft = Offset(
                        (leftPad - label.size.width - 4.dp.toPx()).coerceAtLeast(0f),
                        y - label.size.height / 2f,
                    ),
                )
            }

            // Dates at each end of the x axis.
            val startLabel = measurer.measure(formatShortDay(LocalDate.ofEpochDay(firstDay)), labelStyle)
            drawText(startLabel, topLeft = Offset(leftPad, size.height - startLabel.size.height))
            if (lastDay != firstDay) {
                val endLabel = measurer.measure(formatShortDay(LocalDate.ofEpochDay(lastDay)), labelStyle)
                drawText(
                    endLabel,
                    topLeft = Offset(size.width - rightPad - endLabel.size.width, size.height - endLabel.size.height),
                )
            }

            if (points.isEmpty()) return@Canvas
            val offsets = points.map { Offset(xFor(it.epochDay), yFor(it.value)) }

            if (offsets.size > 1) {
                val line = Path().apply {
                    moveTo(offsets.first().x, offsets.first().y)
                    offsets.drop(1).forEach { lineTo(it.x, it.y) }
                }
                val fill = Path().apply {
                    addPath(line)
                    lineTo(offsets.last().x, topPad + plotHeight)
                    lineTo(offsets.first().x, topPad + plotHeight)
                    close()
                }
                drawPath(
                    fill,
                    Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
                        startY = topPad,
                        endY = topPad + plotHeight,
                    ),
                )
                drawPath(
                    line,
                    lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            offsets.forEachIndexed { i, offset ->
                val isSelected = i == selected
                drawCircle(lineColor, radius = if (isSelected) 6.dp.toPx() else 3.5.dp.toPx(), center = offset)
                if (isSelected) {
                    drawCircle(Color.White, radius = 2.5.dp.toPx(), center = offset)
                }
            }
        }
    }
}

/** The value range of the y axis, padded so the line doesn't touch the edges. */
internal fun yBounds(values: List<Double>): Pair<Double, Double> {
    if (values.isEmpty()) return 0.0 to 1.0
    val min = values.min()
    val max = values.max()
    val span = max - min
    val pad = if (span > 0) span * 0.1 else max(1.0, abs(max) * 0.05)
    return (min - pad) to (max + pad)
}
