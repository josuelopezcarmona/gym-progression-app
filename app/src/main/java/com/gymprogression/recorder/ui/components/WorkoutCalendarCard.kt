package com.gymprogression.recorder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gymprogression.recorder.data.model.CalendarDay
import com.gymprogression.recorder.data.model.CalendarExercise
import com.gymprogression.recorder.data.model.MuscleGroup
import com.gymprogression.recorder.data.model.WorkoutCalendar
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatSets
import com.gymprogression.recorder.ui.theme.groupColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class CalendarMode(val label: String) { DAY("Day"), WEEK("Week"), MONTH("Month") }

private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
private val monthDay = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

/**
 * A calendar of workouts with day, week and month views (week by default). Workout days are
 * highlighted and labelled with the muscle groups trained. [days] maps epoch days to what was
 * done that day.
 */
@Composable
fun WorkoutCalendarCard(
    days: Map<Long, CalendarDay>,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
) {
    var mode by rememberSaveable { mutableStateOf(CalendarMode.WEEK) }
    // The day the current view is built around.
    var anchorDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    // The day picked in month view, whose details show under the grid.
    var pickedDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val anchor = LocalDate.ofEpochDay(anchorDay)

    fun move(step: Long) {
        anchorDay = when (mode) {
            CalendarMode.DAY -> anchor.plusDays(step)
            CalendarMode.WEEK -> anchor.plusWeeks(step)
            CalendarMode.MONTH -> anchor.withDayOfMonth(1).plusMonths(step)
        }.toEpochDay()
    }

    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Workout calendar", style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                CalendarMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = m == mode,
                        onClick = {
                            mode = m
                            if (m == CalendarMode.MONTH) pickedDay = anchorDay
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, CalendarMode.entries.size),
                        icon = {},
                    ) { Text(m.label) }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { move(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous ${mode.label.lowercase()}")
                }
                Text(
                    title(mode, anchor, today),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { move(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next ${mode.label.lowercase()}")
                }
            }
            val showingToday = when (mode) {
                CalendarMode.DAY -> anchor == today
                CalendarMode.WEEK -> WorkoutCalendar.weekStart(anchor) == WorkoutCalendar.weekStart(today)
                CalendarMode.MONTH -> YearMonth.from(anchor) == YearMonth.from(today)
            }
            if (!showingToday) {
                TextButton(
                    onClick = {
                        anchorDay = today.toEpochDay()
                        pickedDay = today.toEpochDay()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text("Back to today") }
            }

            when (mode) {
                CalendarMode.WEEK -> WeekView(anchor, today, days) { date ->
                    anchorDay = date.toEpochDay()
                    mode = CalendarMode.DAY
                }
                CalendarMode.DAY -> DayDetails(days[anchorDay], unit)
                CalendarMode.MONTH -> {
                    MonthView(YearMonth.from(anchor), today, LocalDate.ofEpochDay(pickedDay), days) { date ->
                        pickedDay = date.toEpochDay()
                    }
                    val picked = LocalDate.ofEpochDay(pickedDay)
                    if (YearMonth.from(picked) == YearMonth.from(anchor)) {
                        HorizontalDivider()
                        Text(formatDay(picked, today), style = MaterialTheme.typography.titleSmall)
                        DayDetails(days[pickedDay], unit)
                    } else {
                        Text(
                            "Tap a day to see its workout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun title(mode: CalendarMode, anchor: LocalDate, today: LocalDate): String = when (mode) {
    CalendarMode.DAY -> formatDay(anchor, today)
    CalendarMode.WEEK -> {
        val week = WorkoutCalendar.weekDays(anchor)
        "${week.first().format(monthDay)} – ${week.last().format(monthDay)}, ${week.last().year}"
    }
    CalendarMode.MONTH -> anchor.format(monthTitle)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekView(anchor: LocalDate, today: LocalDate, days: Map<Long, CalendarDay>, onDay: (LocalDate) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WorkoutCalendar.weekDays(anchor).forEach { date ->
            val day = days[date.toEpochDay()]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (day != null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                    )
                    .clickable { onDay(date) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                DateBadge(date, today, worked = day != null)
                Spacer(Modifier.width(12.dp))
                if (day == null) {
                    Text(
                        "Rest",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            day.groups.forEach { GroupChip(it) }
                        }
                        val count = day.exercises.size
                        Text(
                            "$count exercise${if (count == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Text(
            "Tap a day to see its exercises.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Short weekday name over the date number, filled in on workout days and ringed on today. */
@Composable
private fun DateBadge(date: LocalDate, today: LocalDate, worked: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
        Text(
            date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (worked) primary else primary.copy(alpha = 0f))
                .then(if (date == today) Modifier.border(2.dp, primary, CircleShape) else Modifier),
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (worked) FontWeight.Bold else FontWeight.Normal,
                color = if (worked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** A coloured muscle group label, so the colour is never the only cue. */
@Composable
fun GroupChip(group: MuscleGroup, text: String = group.label) {
    val color = groupColor(group)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayDetails(day: CalendarDay?, unit: WeightUnit) {
    if (day == null) {
        Text(
            "No workout logged on this day.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Focused muscles", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            day.muscles.forEach { GroupChip(it.group, it.label) }
        }
        day.exercises.forEach { exercise ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(groupColor(exercise.group)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(exercise.name, style = MaterialTheme.typography.titleSmall)
                }
                Text(quickRead(exercise, unit), style = MaterialTheme.typography.bodyMedium)
                if (exercise.uniform == null) {
                    Text(
                        formatSets(exercise.sets, unit),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** "3 sets × 8 reps · 60 kg", or "3 sets · 22 reps · top 65 kg" when the sets differ. */
internal fun quickRead(exercise: CalendarExercise, unit: WeightUnit): String {
    val sets = "${exercise.setCount} set${if (exercise.setCount == 1) "" else "s"}"
    val uniform = exercise.uniform
    val weight = { kg: Double -> if (kg <= 0.0) "bodyweight" else unit.format(kg) }
    return if (uniform != null) {
        "$sets × ${uniform.reps} reps · ${weight(uniform.weightKg)}"
    } else {
        val top = exercise.topWeightKg
        "$sets · ${exercise.totalReps} reps · ${if (top <= 0.0) "bodyweight" else "top ${unit.format(top)}"}"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthView(
    month: YearMonth,
    today: LocalDate,
    picked: LocalDate,
    days: Map<Long, CalendarDay>,
    onPick: (LocalDate) -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth()) {
            WorkoutCalendar.weekDays(today).forEach { d ->
                Text(
                    d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        WorkoutCalendar.monthCells(month).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp),
                    ) {
                        if (date != null) {
                            val day = days[date.toEpochDay()]
                            val worked = day != null
                            val description = buildString {
                                append(formatDay(date, today))
                                if (day != null) append(", trained ${day.groups.joinToString { it.label }}")
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(if (worked) MaterialTheme.colorScheme.primaryContainer else primary.copy(alpha = 0f))
                                    .then(
                                        when {
                                            date == picked -> Modifier.border(2.dp, primary, CircleShape)
                                            date == today -> Modifier.border(1.dp, primary.copy(alpha = 0.6f), CircleShape)
                                            else -> Modifier
                                        },
                                    )
                                    .clickable { onPick(date) }
                                    .semantics { contentDescription = description },
                            ) {
                                Text(
                                    date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (worked) FontWeight.Bold else FontWeight.Normal,
                                    color = if (worked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                )
                                if (day != null) {
                                    Spacer(Modifier.height(2.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        day.groups.take(3).forEach { group ->
                                            Box(
                                                Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(groupColor(group)),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Colour key for the dots.
        val shownGroups = WorkoutCalendar.monthCells(month).filterNotNull()
            .flatMap { days[it.toEpochDay()]?.groups.orEmpty() }.distinct().sortedBy { it.ordinal }
        if (shownGroups.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                shownGroups.forEach { GroupChip(it) }
            }
        }
    }
}
