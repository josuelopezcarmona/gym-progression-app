package com.gymprogression.recorder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymprogression.recorder.data.model.Muscle

/**
 * A simple front and back body figure. [primary] muscles are filled in the accent colour and
 * [secondary] muscles in a lighter tint. Shapes are drawn on a 100 x 200 grid and scaled to fit.
 */
@Composable
fun BodyFigure(
    primary: List<Muscle>,
    secondary: List<Muscle>,
    modifier: Modifier = Modifier,
    figureHeight: Dp = 180.dp,
) {
    val description = buildString {
        append("Body figure")
        if (primary.isNotEmpty()) append(". Main muscles: ${primary.joinToString { it.label }}")
        if (secondary.isNotEmpty()) append(". Also works: ${secondary.joinToString { it.label }}")
    }
    val primaryKeys = BodyShapes.shapesFor(primary)
    val secondaryKeys = BodyShapes.shapesFor(secondary) - primaryKeys
    Row(
        modifier = modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        FigureView(FigureSide.FRONT, primaryKeys, secondaryKeys, figureHeight, "Front")
        FigureView(FigureSide.BACK, primaryKeys, secondaryKeys, figureHeight, "Back")
    }
}

private enum class FigureSide { FRONT, BACK }

@Composable
private fun FigureView(
    side: FigureSide,
    primaryKeys: Set<String>,
    secondaryKeys: Set<String>,
    figureHeight: Dp,
    label: String,
) {
    val body = MaterialTheme.colorScheme.surfaceVariant
    val muscle = MaterialTheme.colorScheme.outlineVariant
    val strong = MaterialTheme.colorScheme.secondary
    val light = strong.copy(alpha = 0.4f).compositeOver(body)
    val muscles = if (side == FigureSide.FRONT) FrontMuscles else BackMuscles

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.width(figureHeight / 2).height(figureHeight)) {
            val s = minOf(size.width / GRID_WIDTH, size.height / GRID_HEIGHT)
            val dx = (size.width - GRID_WIDTH * s) / 2f
            val dy = (size.height - GRID_HEIGHT * s) / 2f
            translate(dx, dy) {
                scale(s, s, pivot = Offset.Zero) {
                    Silhouette.forEach { drawPath(it, body) }
                    muscles.forEach { (key, paths) ->
                        val color: Color = when (key) {
                            in primaryKeys -> strong
                            in secondaryKeys -> light
                            else -> muscle
                        }
                        paths.forEach { path ->
                            drawPath(path, color)
                            drawPath(path, body, style = Stroke(width = 0.8f, join = StrokeJoin.Round))
                        }
                    }
                }
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val GRID_WIDTH = 100f
private const val GRID_HEIGHT = 200f

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private val Silhouette: List<Path> by lazy { BodyShapes.silhouette.map(::parse) }
private val FrontMuscles: Map<String, List<Path>> by lazy { BodyShapes.front.mapValues { (_, v) -> v.map(::parse) } }
private val BackMuscles: Map<String, List<Path>> by lazy { BodyShapes.back.mapValues { (_, v) -> v.map(::parse) } }

/** SVG-style path data for the figure. Kept as plain strings so they are easy to tweak and test. */
internal object BodyShapes {
    val silhouette: List<String> = listOf(
        "M39,18 A11,13 0 1,0 61,18 A11,13 0 1,0 39,18 Z",
        "M45,28 L55,28 L56,38 L44,38 Z",
        "M32,38 L50,36 L68,38 L73,46 L72,62 L68,82 L68,108 L32,108 L32,82 L28,62 L27,46 Z",
        "M29,40 L24,42 L20,50 L18,62 L15,78 L12,96 L10,116 L16,118 L20,98 L24,80 L28,64 L30,52 Z",
        "M71,40 L76,42 L80,50 L82,62 L85,78 L88,96 L90,116 L84,118 L80,98 L76,80 L72,64 L70,52 Z",
        "M32,104 L50,108 L49,130 L48,156 L47,192 L38,194 L37,160 L34,132 Z",
        "M68,104 L50,108 L51,130 L52,156 L53,192 L62,194 L63,160 L66,132 Z",
    )

    val front: Map<String, List<String>> = mapOf(
        "CHEST" to listOf(
            "M35,44 L42,42 L49,44 L49,58 L43,62 L36,60 L32,52 Z",
            "M65,44 L58,42 L51,44 L51,58 L57,62 L64,60 L68,52 Z",
        ),
        "SHOULDER" to listOf(
            "M30,41 L25,43 L22,50 L23,56 L28,55 L31,48 Z",
            "M70,41 L75,43 L78,50 L77,56 L72,55 L69,48 Z",
        ),
        "BICEP" to listOf(
            "M22,59 L27,59 L26,70 L22,80 L18,79 L20,68 Z",
            "M78,59 L73,59 L74,70 L78,80 L82,79 L80,68 Z",
        ),
        "FOREARM" to listOf(
            "M18,84 L22,84 L19,100 L15,112 L12,111 L15,97 Z",
            "M82,84 L78,84 L81,100 L85,112 L88,111 L85,97 Z",
        ),
        "ABS" to listOf(
            "M43,64 L57,64 L58,84 L56,100 L44,100 L42,84 Z",
        ),
        "QUAD" to listOf(
            "M35,110 L48,112 L47,134 L45,150 L40,150 L37,134 Z",
            "M65,110 L52,112 L53,134 L55,150 L60,150 L63,134 Z",
        ),
        "CALF" to listOf(
            "M39,160 L46,160 L46,176 L44,186 L41,186 L39,176 Z",
            "M61,160 L54,160 L54,176 L56,186 L59,186 L61,176 Z",
        ),
    )

    val back: Map<String, List<String>> = mapOf(
        "TRAPS" to listOf(
            "M44,37 L56,37 L63,44 L50,52 L37,44 Z",
        ),
        "LATS" to listOf(
            "M33,47 L48,54 L49,78 L44,88 L36,80 L31,62 Z",
            "M67,47 L52,54 L51,78 L56,88 L64,80 L69,62 Z",
        ),
        "LOWERBACK" to listOf(
            "M44,90 L56,90 L57,104 L43,104 Z",
        ),
        "SHOULDER" to listOf(
            "M30,41 L25,43 L22,50 L23,56 L28,55 L31,48 Z",
            "M70,41 L75,43 L78,50 L77,56 L72,55 L69,48 Z",
        ),
        "TRICEP" to listOf(
            "M22,59 L27,59 L26,70 L22,80 L18,79 L20,68 Z",
            "M78,59 L73,59 L74,70 L78,80 L82,79 L80,68 Z",
        ),
        "FOREARM" to listOf(
            "M18,84 L22,84 L19,100 L15,112 L12,111 L15,97 Z",
            "M82,84 L78,84 L81,100 L85,112 L88,111 L85,97 Z",
        ),
        "GLUTE" to listOf(
            "M34,107 L49,109 L49,122 L42,127 L35,123 Z",
            "M66,107 L51,109 L51,122 L58,127 L65,123 Z",
        ),
        "HAM" to listOf(
            "M36,128 L48,130 L47,148 L40,150 L37,140 Z",
            "M64,128 L52,130 L53,148 L60,150 L63,140 Z",
        ),
        "CALF" to listOf(
            "M38,156 L46,156 L47,170 L44,184 L41,184 L38,170 Z",
            "M62,156 L54,156 L53,170 L56,184 L59,184 L62,170 Z",
        ),
    )

    /** The figure shapes that show a muscle. Some muscles share a shape (e.g. middle back uses lats). */
    fun shapesFor(muscle: Muscle): Set<String> = when (muscle) {
        Muscle.CHEST -> setOf("CHEST")
        Muscle.LATS, Muscle.MIDDLE_BACK -> setOf("LATS")
        Muscle.LOWER_BACK -> setOf("LOWERBACK")
        Muscle.TRAPS, Muscle.NECK -> setOf("TRAPS")
        Muscle.QUADRICEPS, Muscle.ADDUCTORS -> setOf("QUAD")
        Muscle.HAMSTRINGS -> setOf("HAM")
        Muscle.GLUTES, Muscle.ABDUCTORS -> setOf("GLUTE")
        Muscle.CALVES -> setOf("CALF")
        Muscle.BICEPS -> setOf("BICEP")
        Muscle.TRICEPS -> setOf("TRICEP")
        Muscle.FOREARMS -> setOf("FOREARM")
        Muscle.SHOULDERS -> setOf("SHOULDER")
        Muscle.ABDOMINALS -> setOf("ABS")
    }

    fun shapesFor(muscles: List<Muscle>): Set<String> = muscles.flatMap(::shapesFor).toSet()
}
