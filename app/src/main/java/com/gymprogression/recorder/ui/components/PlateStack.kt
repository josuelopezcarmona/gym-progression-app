package com.gymprogression.recorder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A small stack of weight plates with the weight written across it.
 * Heavier sets get a taller stack, from 1 plate up to 5.
 */
@Composable
fun PlateStack(weightKg: Double, label: String, modifier: Modifier = Modifier) {
    val plates = plateCount(weightKg)
    val plateColor = MaterialTheme.colorScheme.primary
    val edgeColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
    Box(modifier.size(width = 88.dp, height = 48.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(width = 88.dp, height = 48.dp)) {
            val plateHeight = size.height / 5f
            val gap = 1.dp.toPx()
            // Center the stack vertically, bottom plate widest.
            val stackHeight = plates * plateHeight
            val bottom = (size.height + stackHeight) / 2f
            repeat(plates) { i ->
                val widthFraction = 1f - i * 0.07f
                val w = size.width * widthFraction
                val top = bottom - (i + 1) * plateHeight
                drawRoundRect(
                    color = plateColor,
                    topLeft = Offset((size.width - w) / 2f, top + gap / 2),
                    size = Size(w, plateHeight - gap),
                    cornerRadius = CornerRadius(plateHeight / 2.5f),
                )
                drawLine(
                    color = edgeColor,
                    start = Offset((size.width - w) / 2f + plateHeight / 2, top + plateHeight * 0.35f),
                    end = Offset((size.width + w) / 2f - plateHeight / 2, top + plateHeight * 0.35f),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
        Text(
            label,
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

/** 0 kg (bodyweight) shows 1 plate; then one more plate per 40 kg, up to 5. */
fun plateCount(weightKg: Double): Int =
    if (weightKg <= 0.0) 1 else (1 + (weightKg / 40.0).toInt()).coerceIn(1, 5)
