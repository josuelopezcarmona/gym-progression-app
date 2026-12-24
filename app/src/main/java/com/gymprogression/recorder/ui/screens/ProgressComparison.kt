package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.gymprogression.recorder.data.model.LiftComparison
import com.gymprogression.recorder.data.model.Period
import com.gymprogression.recorder.data.model.PeriodComparison
import com.gymprogression.recorder.data.model.PeriodRecord
import com.gymprogression.recorder.data.model.StrengthChange
import com.gymprogression.recorder.data.model.Timeline
import com.gymprogression.recorder.data.model.percentChange
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.components.BentoCard
import com.gymprogression.recorder.ui.components.LegendRow
import com.gymprogression.recorder.ui.components.PeriodChart
import com.gymprogression.recorder.ui.components.PeriodLegend
import com.gymprogression.recorder.ui.components.PeriodLine
import com.gymprogression.recorder.ui.components.countingValue
import com.gymprogression.recorder.ui.components.growOnScreen
import com.gymprogression.recorder.ui.components.pulseOnNew
import com.gymprogression.recorder.ui.components.valueRange
import com.gymprogression.recorder.ui.formatShortDay
import com.gymprogression.recorder.ui.theme.ComparisonTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** What each range calls its two periods. The "in" forms finish a sentence. */
enum class PeriodNames(
    val title: String,
    val previous: String,
    val current: String,
    val inPrevious: String,
    val inCurrent: String,
) {
    WEEK("This week vs last week", "Last week", "This week", "last week", "this week"),
    MONTH("This month vs last month", "Last month", "This month", "last month", "this month"),
    YEAR("This year vs last year", "Last year", "This year", "last year", "this year"),
    OVERALL(
        "First 4 weeks vs latest 4 weeks", "First 4 weeks", "Latest 4 weeks",
        "in your first 4 weeks", "in the latest 4 weeks",
    ),
    ;

    companion object {
        fun of(timeline: Timeline): PeriodNames = when (timeline) {
            Timeline.WEEK -> WEEK
            Timeline.MONTH -> MONTH
            Timeline.YEAR -> YEAR
            Timeline.ALL -> OVERALL
        }
    }
}

private val dayWithYear = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

/** "Nov 25 – Dec 24", with years when the period isn't entirely in [today]'s year. */
fun formatPeriod(period: Period, today: LocalDate): String {
    val start = LocalDate.ofEpochDay(period.startDay)
    val end = LocalDate.ofEpochDay(period.endDay)
    return if (start.year == today.year && end.year == today.year) {
        "${formatShortDay(start)} – ${formatShortDay(end)}"
    } else {
        "${start.format(dayWithYear)} – ${end.format(dayWithYear)}"
    }
}

/** Whether a change is good, bad, or neither. */
enum class Verdict { BETTER, WORSE, NEUTRAL }

/** One thing measured in both periods, in the unit it is shown in. Null means nothing was logged. */
data class Metric(
    val name: String,
    val previous: Double?,
    val current: Double?,
    /** Formats a value or the size of a change, such as "102.5 kg". */
    val format: (Double) -> String,
    /** Said in place of a missing value. */
    val missing: String,
    /** False when up isn't better than down, as with body weight while there is no goal. */
    val moreIsBetter: Boolean = true,
    /** Whether it has a row in the previous and current columns. */
    val inColumns: Boolean = true,
) {
    val percent: Double? get() = percentChange(previous, current)

    val verdict: Verdict
        get() = percent.let {
            when {
                it == null || !moreIsBetter || rounded(it) == 0.0 -> Verdict.NEUTRAL
                it > 0 -> Verdict.BETTER
                else -> Verdict.WORSE
            }
        }

    /** "▲ +5 kg (+4.9%)", or null without two values. */
    val deltaText: String?
        get() {
            val change = percent ?: return null
            if (rounded(change) == 0.0) return "No change"
            val amount = format(abs((current ?: 0.0) - (previous ?: 0.0)))
            return "${signed(change, amount)} (${formatPercent(change)})"
        }

    /** The whole comparison as one sentence, for TalkBack. */
    fun spoken(names: PeriodNames): String {
        val before = previous?.let { "${format(it)} ${names.inPrevious}" } ?: "$missing ${names.inPrevious}"
        val now = current?.let { "${format(it)} ${names.inCurrent}" } ?: "$missing ${names.inCurrent}"
        val change = percent?.let { ", ${spokenPercent(it)}" }.orEmpty()
        val judged = when (verdict) {
            Verdict.BETTER -> ", better"
            Verdict.WORSE -> ", worse"
            Verdict.NEUTRAL -> ""
        }
        return "$name: $before, $now$change$judged"
    }
}

private fun rounded(percent: Double): Double = Math.round(percent * 10) / 10.0

/** "▲ +5 kg" or "▼ −5 kg". */
private fun signed(change: Double, amount: String): String = if (change > 0) "▲ +$amount" else "▼ \u2212$amount"

/** "up 4.9%", "down 2.0%" or "no change". */
fun spokenPercent(percent: Double): String {
    val size = String.format(Locale.US, "%.1f", abs(rounded(percent)))
    return when {
        rounded(percent) > 0 -> "up $size%"
        rounded(percent) < 0 -> "down $size%"
        else -> "no change"
    }
}

/** The metrics in their fixed order, leaving out any that neither period has. */
fun metricsFor(comparison: PeriodComparison, liftNames: Map<Long, String>, unit: WeightUnit): List<Metric> {
    val previous = comparison.previous
    val current = comparison.current
    val weight: (Double) -> String = { "${trimmed(it)} ${unit.symbol}" }
    fun plural(one: String): (Double) -> String =
        { value -> Math.round(value).let { "$it $one${if (it == 1L) "" else "s"}" } }

    return buildList {
        comparison.lifts.forEach { lift ->
            add(
                Metric(
                    name = "${liftNames[lift.exerciseId].orEmpty()} e1RM",
                    previous = lift.previousKg?.let(unit::fromKg),
                    current = lift.currentKg?.let(unit::fromKg),
                    format = weight,
                    missing = "Not trained",
                ),
            )
        }
        add(
            Metric(
                "Workouts",
                previous.workouts.toDouble().takeIf { previous.hasWorkouts },
                current.workouts.toDouble().takeIf { current.hasWorkouts },
                plural("workout"), "No workouts", inColumns = false,
            ),
        )
        add(
            Metric(
                "Total sets",
                previous.sets.toDouble().takeIf { previous.hasWorkouts },
                current.sets.toDouble().takeIf { current.hasWorkouts },
                plural("set"), "No sets",
            ),
        )
        add(
            Metric(
                "Total volume",
                kgToThousandLb(previous.volumeKg).takeIf { previous.volumeKg > 0 },
                kgToThousandLb(current.volumeKg).takeIf { current.volumeKg > 0 },
                ::formatThousandLb, "No weight lifted",
            ),
        )
        add(
            Metric(
                "Average body weight",
                previous.bodyWeightKg?.let(unit::fromKg),
                current.bodyWeightKg?.let(unit::fromKg),
                weight, "No weigh-ins",
                moreIsBetter = false,
            ),
        )
    }.filter { it.previous != null || it.current != null }
}

/** One decimal, dropped when it is zero: "80" or "82.5". */
private fun trimmed(value: Double): String {
    val tenths = Math.round(value * 10) / 10.0
    return if (tenths % 1.0 == 0.0) tenths.toLong().toString() else String.format(Locale.US, "%.1f", tenths)
}

@Composable
private fun Verdict.barColor(): Color = when (this) {
    Verdict.BETTER -> ComparisonTheme.colors.better
    Verdict.WORSE -> ComparisonTheme.colors.worse
    Verdict.NEUTRAL -> ComparisonTheme.colors.neutral
}

@Composable
private fun Verdict.textColor(): Color = when (this) {
    Verdict.BETTER -> ComparisonTheme.colors.betterText
    Verdict.WORSE -> ComparisonTheme.colors.worseText
    Verdict.NEUTRAL -> ComparisonTheme.colors.neutral
}

private fun verdictOf(percent: Double): Verdict = when {
    rounded(percent) > 0 -> Verdict.BETTER
    rounded(percent) < 0 -> Verdict.WORSE
    else -> Verdict.NEUTRAL
}

/** Which dates each name and colour stands for. */
@Composable
fun PeriodKey(comparison: PeriodComparison, names: PeriodNames, today: LocalDate) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LegendRow(
            "${names.previous}: ${formatPeriod(comparison.periods.previous, today)}",
            ComparisonTheme.colors.previous, dashed = true,
        )
        LegendRow(
            "${names.current}: ${formatPeriod(comparison.periods.current, today)}",
            ComparisonTheme.colors.current, dashed = false,
        )
    }
}

@Composable
fun ResultBadge(strength: StrengthChange) {
    val verdict = verdictOf(strength.percent)
    val text = when (verdict) {
        Verdict.BETTER -> "▲ Stronger: ${formatPercent(strength.percent)} e1RM"
        Verdict.WORSE -> "▼ Weaker: ${formatPercent(strength.percent)} e1RM"
        Verdict.NEUTRAL -> "Same strength: no change in e1RM"
    }
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = verdict.textColor(),
        modifier = Modifier
            .background(verdict.barColor().copy(alpha = 0.12f), MaterialTheme.shapes.small)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = text.trimStart('▲', '▼', ' ') },
    )
}

/** Where each summary card leads. */
class BentoActions(
    val onStrength: () -> Unit,
    val onExercise: (Long) -> Unit,
    val onBodyWeight: () -> Unit,
    val onWorkouts: () -> Unit,
)

/** The summary grid. Cards without data are left out and the rest close the gap. */
@Composable
fun BentoGrid(
    comparison: PeriodComparison,
    names: PeriodNames,
    liftNames: Map<Long, String>,
    unit: WeightUnit,
    stacked: Boolean,
    actions: BentoActions,
) {
    val before = comparison.previous
    val now = comparison.current
    val bodyWeight: (@Composable (Modifier) -> Unit)? =
        if (before.bodyWeightKg != null && now.bodyWeightKg != null) {
            { BodyWeightChangeCard(before.bodyWeightKg, now.bodyWeightKg, names, unit, actions.onBodyWeight, it) }
        } else {
            null
        }
    val workouts: (@Composable (Modifier) -> Unit)? =
        if (before.hasWorkouts && now.hasWorkouts) {
            { WorkoutCountCard(before.workouts, now.workouts, names, actions.onWorkouts, it) }
        } else {
            null
        }
    val record: (@Composable (Modifier) -> Unit)? = comparison.bestRecord?.let { best ->
        { RecordCard(best, liftNames[best.exerciseId].orEmpty(), unit, { actions.onExercise(best.exerciseId) }, it) }
    }
    val improving: (@Composable (Modifier) -> Unit)? = comparison.topImproving?.let { lift ->
        { TopLiftCard(lift, liftNames[lift.exerciseId].orEmpty(), { actions.onExercise(lift.exerciseId) }, it) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        comparison.strength?.let { StrengthChangeCard(it, comparison, names, actions.onStrength) }

        if (!stacked && bodyWeight != null && workouts != null && record != null && improving != null) {
            // Tall over short beside short over tall, so the four cards interlock.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(GAP)) {
                    workouts(Modifier.fillMaxWidth().weight(TALL))
                    record(Modifier.fillMaxWidth().weight(SHORT))
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(GAP)) {
                    improving(Modifier.fillMaxWidth().weight(SHORT))
                    bodyWeight(Modifier.fillMaxWidth().weight(TALL))
                }
            }
        } else {
            listOfNotNull(bodyWeight, workouts, record, improving).chunked(if (stacked) 1 else 2).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    row.forEach { card -> card(Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

private val GAP: Dp = 16.dp
private const val TALL = 3f
private const val SHORT = 2f

@Composable
private fun CardTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun CardNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A big number that counts to its new value. TalkBack only hears where it ends. */
@Composable
private fun CountingText(value: Double, style: TextStyle, color: Color, format: (Double) -> String) {
    val shown = countingValue(value)
    val final = format(value)
    Text(
        withSmallArrow(format(shown)),
        style = style,
        color = color,
        modifier = Modifier.clearAndSetSemantics { contentDescription = final.trimStart('▲', '▼', ' ') },
    )
}

/** At full size the arrow would outweigh the number next to it. */
private fun withSmallArrow(text: String): AnnotatedString = buildAnnotatedString {
    if (text.startsWith('▲') || text.startsWith('▼')) {
        withStyle(SpanStyle(fontSize = 0.6.em)) { append(text.take(1)) }
        append(text.drop(1))
    } else {
        append(text)
    }
}

/** "▲ +4.2%". The arrow and the sign carry the direction without colour. */
private fun arrowPercent(value: Double): String = when {
    rounded(value) > 0 -> "▲ ${formatPercent(value)}"
    rounded(value) < 0 -> "▼ ${formatPercent(value)}"
    else -> formatPercent(0.0)
}

@Composable
private fun StrengthChangeCard(
    strength: StrengthChange,
    comparison: PeriodComparison,
    names: PeriodNames,
    onClick: () -> Unit,
) {
    val colors = ComparisonTheme.colors
    val lines = listOf(
        PeriodLine(names.previous, comparison.periods.previous, strength.previousLine, colors.previous, dashed = true),
        PeriodLine(names.current, comparison.periods.current, strength.currentLine, colors.current),
    )
    BentoCard(onClick, "Show the strength index", Modifier.fillMaxWidth(), padding = 20.dp) {
        CardTitle("Overall strength")
        CountingText(
            strength.percent, MaterialTheme.typography.displayLarge, verdictOf(strength.percent).textColor(), ::arrowPercent,
        )
        CardNote(
            if (strength.lifts == 1) {
                "e1RM change of the only index lift trained in both periods"
            } else {
                "Average e1RM change of the ${strength.lifts} index lifts trained in both periods"
            },
        )
        PeriodChart(
            lines = lines,
            range = valueRange(lines),
            formatY = { "${Math.round(it)}%" },
            description = "Overall strength: ${names.current.lowercase()} against ${names.previous.lowercase()}, " +
                spokenPercent(strength.percent),
            height = 160.dp,
            modifier = Modifier.padding(top = 8.dp),
        )
        PeriodLegend(lines)
        CardNote("Your best so far, from the day every lift has been trained. 100% is the best of the previous period.")
    }
}

@Composable
private fun BodyWeightChangeCard(
    previousKg: Double,
    currentKg: Double,
    names: PeriodNames,
    unit: WeightUnit,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val before = unit.fromKg(previousKg)
    val now = unit.fromKg(currentKg)
    BentoCard(onClick, "Show the body weight chart", modifier) {
        CardTitle("Body weight")
        CountingText(
            now - before, MaterialTheme.typography.displaySmall, MaterialTheme.colorScheme.onSurface,
        ) { change ->
            val size = trimmed(abs(change))
            if (size == "0") "0 ${unit.symbol}" else signed(change, "$size ${unit.symbol}")
        }
        CardNote("Average ${trimmed(now)} ${unit.symbol} ${names.inCurrent}, ${trimmed(before)} ${unit.symbol} ${names.inPrevious}")
    }
}

@Composable
private fun WorkoutCountCard(previous: Int, current: Int, names: PeriodNames, onClick: () -> Unit, modifier: Modifier) {
    BentoCard(onClick, "Show the workout calendar", modifier) {
        CardTitle("Workouts")
        CountingText(current.toDouble(), MaterialTheme.typography.displayMedium, MaterialTheme.colorScheme.onSurface) {
            Math.round(it).toString()
        }
        CardNote("${names.current}, compared with $previous ${names.inPrevious}")
        val most = maxOf(previous, current).toFloat()
        CountBar(previous / most, ComparisonTheme.colors.previous)
        CountBar(current / most, ComparisonTheme.colors.current)
    }
}

@Composable
private fun CountBar(fraction: Float, color: Color) {
    Canvas(Modifier.fillMaxWidth().padding(top = 4.dp).height(8.dp)) {
        drawRoundRect(color, size = Size(size.width * fraction, size.height), cornerRadius = CornerRadius(size.height / 2))
    }
}

@Composable
private fun RecordCard(record: PeriodRecord, lift: String, unit: WeightUnit, onClick: () -> Unit, modifier: Modifier) {
    val pulse = pulseOnNew("${record.exerciseId}/${record.epochDay}/${record.oneRepMaxKg}")
    BentoCard(onClick, "Show $lift charts", modifier.then(pulse)) {
        Text("New e1RM record", style = MaterialTheme.typography.titleSmall, color = ComparisonTheme.colors.recordText)
        CountingText(
            unit.fromKg(record.oneRepMaxKg), MaterialTheme.typography.headlineSmall, MaterialTheme.colorScheme.onSurface,
        ) { "${trimmed(it)} ${unit.symbol}" }
        CardNote("$lift, ${formatShortDay(LocalDate.ofEpochDay(record.epochDay))}")
    }
}

@Composable
private fun TopLiftCard(lift: LiftComparison, name: String, onClick: () -> Unit, modifier: Modifier) {
    BentoCard(onClick, "Show $name charts", modifier) {
        CardTitle("Most improved")
        CountingText(
            lift.changePercent ?: 0.0, MaterialTheme.typography.headlineSmall, ComparisonTheme.colors.betterText, ::arrowPercent,
        )
        CardNote(name)
    }
}

/** A plain outlined card for everything that isn't tappable. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    border: BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    spacing: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = border,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

/** Everything one period's column needs. */
data class PeriodSide(
    val heading: String,
    val name: String,
    val dates: String,
    val color: Color,
    val dashed: Boolean,
    val winner: Boolean,
    val values: List<Pair<String, String>>,
    /** Said in place of the values when nothing at all was logged. */
    val emptyMessage: String?,
)

@Composable
fun periodSides(
    comparison: PeriodComparison,
    metrics: List<Metric>,
    names: PeriodNames,
    today: LocalDate,
): Pair<PeriodSide, PeriodSide> {
    val change = comparison.strength?.percent?.let(::verdictOf)
    val rows = metrics.filter { it.inColumns }
    val previous = PeriodSide(
        heading = "Previous",
        name = names.previous,
        dates = formatPeriod(comparison.periods.previous, today),
        color = ComparisonTheme.colors.previous,
        dashed = true,
        winner = change == Verdict.WORSE,
        values = rows.map { it.name to (it.previous?.let(it.format) ?: it.missing) },
        emptyMessage = "Nothing logged ${names.inPrevious}.".takeIf { metrics.all { it.previous == null } },
    )
    val current = PeriodSide(
        heading = "Current",
        name = names.current,
        dates = formatPeriod(comparison.periods.current, today),
        color = ComparisonTheme.colors.current,
        dashed = false,
        winner = change == Verdict.BETTER,
        values = rows.map { it.name to (it.current?.let(it.format) ?: it.missing) },
        emptyMessage = "Nothing logged ${names.inCurrent}.".takeIf { metrics.all { it.current == null } },
    )
    return previous to current
}

@Composable
fun PeriodSideHeader(side: PeriodSide, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(side.heading, style = MaterialTheme.typography.titleMedium)
        LegendRow(side.name, side.color, side.dashed)
        CardNote(side.dates)
    }
}

/** A period's values. The stronger period is ringed in its colour and says so. */
@Composable
fun PeriodSideCard(side: PeriodSide, showHeader: Boolean, modifier: Modifier = Modifier) {
    val border = if (side.winner) {
        BorderStroke(2.dp, side.color)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Panel(modifier, border, spacing = 12.dp) {
        if (showHeader) {
            PeriodSideHeader(side)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (side.emptyMessage != null) {
            CardNote(side.emptyMessage)
        } else {
            side.values.forEach { (name, value) ->
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    CardNote(name)
                    Text(value, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        if (side.winner) {
            Text("Stronger period", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Two equal columns with the metrics in the same order. */
@Composable
fun PeriodColumns(previous: PeriodSide, current: PeriodSide) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP)) {
        PeriodSideCard(previous, showHeader = true, Modifier.weight(1f).fillMaxHeight())
        PeriodSideCard(current, showHeader = true, Modifier.weight(1f).fillMaxHeight())
    }
}

/**
 * One bar per metric, by percent change, on a scale set by the largest one. Bars run right from
 * the middle for more and left for less, so their direction reads without colour too.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DifferenceCard(metrics: List<Metric>, names: PeriodNames) {
    val largest = metrics.maxOf { abs(it.percent ?: 0.0) }
    Panel(spacing = 16.dp) {
        metrics.forEach { metric ->
            val spoken = metric.spoken(names)
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
            ) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(metric.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp))
                    Text(
                        metric.deltaText.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = metric.verdict.textColor(),
                    )
                }
                DeltaBar(
                    fraction = if (largest == 0.0) 0f else ((metric.percent ?: 0.0) / largest).toFloat(),
                    color = metric.verdict.barColor(),
                )
            }
        }
        CardNote("Bar lengths compare percent changes.")
        if (metrics.any { !it.moreIsBetter }) {
            CardNote("Body weight is shown without a good or bad color, because the app doesn't know your goal.")
        }
    }
}

/** [fraction] runs from −1 (full width to the left) to 1 (full width to the right). */
@Composable
private fun DeltaBar(fraction: Float, color: Color) {
    val (onScreen, progress) = growOnScreen()
    val axis = MaterialTheme.colorScheme.outline
    Canvas(onScreen.fillMaxWidth().height(14.dp)) {
        val middle = size.width / 2
        val length = middle * abs(fraction) * progress()
        val barHeight = 10.dp.toPx()
        drawRoundRect(
            color,
            topLeft = Offset(if (fraction < 0) middle - length else middle, (size.height - barHeight) / 2),
            size = Size(length, barHeight),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )
        drawLine(axis, Offset(middle, 0f), Offset(middle, size.height), strokeWidth = 1.dp.toPx())
    }
}
