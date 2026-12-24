package com.gymprogression.recorder.ui.components

import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymprogression.recorder.ui.theme.ComparisonTheme
import com.gymprogression.recorder.ui.theme.LocalReducedMotion
import kotlin.math.ceil

/**
 * A segmented control with a filled block that slides to the selected option, and a light tick.
 * With large text, more than two options wrap onto two rows instead of being cut off.
 */
@Composable
fun <T> SegmentedToggle(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val columns = if (fontScale > LARGE_TEXT && options.size > 2) ceil(options.size / 2f).toInt() else options.size
    val cellHeight = 48.dp * fontScale.coerceAtLeast(1f)
    val shape = MaterialTheme.shapes.small

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val cellWidth = maxWidth / columns
        val index = options.indexOf(selected).coerceAtLeast(0)
        val move = if (LocalReducedMotion.current) snap<Dp>() else tween<Dp>(200)
        val x by animateDpAsState(cellWidth * (index % columns), move, label = "indicator x")
        val y by animateDpAsState(cellHeight * (index / columns), move, label = "indicator y")
        Box(
            Modifier
                .offset { IntOffset(x.roundToPx(), y.roundToPx()) }
                .size(cellWidth, cellHeight)
                .padding(4.dp)
                .background(ComparisonTheme.colors.current, shape),
        )
        Column(Modifier.selectableGroup()) {
            options.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { option ->
                        val isSelected = option == selected
                        val interactions = remember { MutableInteractionSource() }
                        val focused by interactions.collectIsFocusedAsState()
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(cellHeight)
                                .clip(shape)
                                .then(
                                    if (focused) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, shape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .selectable(
                                    selected = isSelected,
                                    interactionSource = interactions,
                                    indication = ripple(),
                                    role = Role.Tab,
                                    onClick = {
                                        if (!isSelected) {
                                            haptics.performHapticFeedback(segmentTick)
                                            onSelect(option)
                                        }
                                    },
                                ),
                        ) {
                            Text(
                                label(option),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) ComparisonTheme.colors.onCurrent else LocalContentColor.current,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Above this font scale, things that sit next to each other are stacked instead. */
const val LARGE_TEXT = 1.3f

/** The segment tick only exists from Android 14. */
private val segmentTick: HapticFeedbackType
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackType.SegmentTick
    } else {
        HapticFeedbackType.TextHandleMove
    }
