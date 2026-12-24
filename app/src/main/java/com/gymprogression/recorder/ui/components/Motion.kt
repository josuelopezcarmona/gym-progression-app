package com.gymprogression.recorder.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.onClick as clickAction
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymprogression.recorder.ui.theme.LocalReducedMotion

/** Counts from the value shown before to [target]. The first value is shown straight away. */
@Composable
fun countingValue(target: Double): Double {
    val reduced = LocalReducedMotion.current
    val shown = remember { Animatable(target.toFloat()) }
    LaunchedEffect(target, reduced) {
        if (reduced) shown.snapTo(target.toFloat()) else shown.animateTo(target.toFloat(), tween(300))
    }
    return if (reduced || shown.value == target.toFloat()) target else shown.value.toDouble()
}

/**
 * Goes from 0 to 1 once the element carrying the returned modifier is on screen, for bars that
 * grow into place.
 */
@Composable
fun growOnScreen(): Pair<Modifier, () -> Float> {
    val reduced = LocalReducedMotion.current
    if (reduced) return Modifier to { 1f }
    var seen by remember { mutableStateOf(false) }
    val progress = animateFloatAsState(if (seen) 1f else 0f, tween(300), label = "grow")
    val modifier = Modifier.onGloballyPositioned { if (!seen && it.boundsInWindow() != Rect.Zero) seen = true }
    return modifier to { progress.value }
}

/**
 * One brief pulse whenever [key] becomes something new. It is remembered, so scrolling away and
 * back doesn't repeat it.
 */
@Composable
fun pulseOnNew(key: String): Modifier {
    val reduced = LocalReducedMotion.current
    var seenKey by rememberSaveable { mutableStateOf("") }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(key, reduced) {
        if (seenKey != key) {
            seenKey = key
            if (!reduced) {
                scale.animateTo(1.04f, tween(140))
                scale.animateTo(1f, tween(160))
            }
        }
    }
    return Modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** A summary card that opens the matching part of the page. [clickLabel] tells TalkBack where. */
@Composable
fun BentoCard(
    onClick: () -> Unit,
    clickLabel: String,
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    val reduced = LocalReducedMotion.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (pressed && !reduced) 0.98f else 1f, tween(150), label = "press")
    Surface(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { clickAction(label = clickLabel, action = null) },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (focused) {
            BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        interactionSource = interactions,
    ) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}
