package com.gymprogression.recorder.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gymprogression.recorder.data.model.CalendarMath
import com.gymprogression.recorder.data.model.MuscleGroup
import com.gymprogression.recorder.data.model.WorkoutDay
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatQuickRead
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

enum class CalendarMode(val label: String) { DAY("Day"), WEEK("Week"), MONTH("Month") }

/** A colour for each muscle group, used on the calendar. White text is readable on all of them. */
fun MuscleGroup.color(): Color = when (this) {
    MuscleGroup.CHEST -> Color(0xFFC62828)
    MuscleGroup.BACK -> Color(0xFF1565C0)
    MuscleGroup.LEGS -> Color(0xFF2E7D32)
    MuscleGroup.ARMS -> Color(0xFF6A1B9A)
    MuscleGroup.OTHER -> Color(0xFFB45309)
}

/** A coloured pill with the group's name. */
@Composable
fun MuscleGroupChip(group: MuscleGroup) {
    Surface(color = group.color(), contentColor = Color.White, shape = RoundedCornerShape(50)) {
        Text(
            group.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
private val weekdayShort = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())

/**
 * Workout calendar with Day, Week (default) and Month views. [days] maps an epoch day to what was
 * logged that day. Tapping a day in the week opens it in the Day view; tapping a day in the month
 * shows its workout below the grid.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutCalendar(
    days: Map<Long, WorkoutDay>,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
) {
    var mode by rememberSaveable { mutableStateOf(CalendarMode.WEEK) }
    var selectedDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            CalendarMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = m == mode,
                    onClick = { mode = m },
                    shape = SegmentedButtonDefaults.itemShape(i, CalendarMode.entries.size),
                    icon = {},
                ) { Text(m.label) }
            }
        }

        val week = CalendarMath.weekOf(selected, firstDay)
        val title = when (mode) {
            CalendarMode.DAY -> formatDay(selected, today)
            CalendarMode.WEEK -> "${week.first().format(shortDate)} \u2013 ${week.last().format(shortDate)}, ${week.last().year}"
            CalendarMode.MONTH -> selected.format(monthTitle)
        }
        fun move(step: Long) {
            selectedDay = when (mode) {
                CalendarMode.DAY -> selected.plusDays(step)
                CalendarMode.WEEK -> selected.plusWeeks(step)
                CalendarMode.MONTH -> selected.plusMonths(step)
            }.toEpochDay()
        }
        val period = when (mode) {
            CalendarMode.DAY -> "day"
            CalendarMode.WEEK -> "week"
            CalendarMode.MONTH -> "month"
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { move(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous $period")
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { move(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next $period")
            }
        }
        val showsToday = when (mode) {
            CalendarMode.DAY -> selected == today
            CalendarMode.WEEK -> today in week
            CalendarMode.MONTH -> YearMonth.from(selected) == YearMonth.from(today)
        }
        if (!showsToday) {
            TextButton(
                onClick = { selectedDay = today.toEpochDay() },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Back to today") }
        }

        when (mode) {
            CalendarMode.WEEK -> WeekView(week, days, today) { date ->
                selectedDay = date.toEpochDay()
                mode = CalendarMode.DAY
            }
            CalendarMode.DAY -> DayDetails(days[selectedDay], unit)
            CalendarMode.MONTH -> {
                MonthView(YearMonth.from(selected), firstDay, days, selected, today) { selectedDay = it.toEpochDay() }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text(formatDay(selected, today), style = MaterialTheme.typography.titleSmall)
                DayDetails(days[selectedDay], unit)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekView(week: List<LocalDate>, days: Map<Long, WorkoutDay>, today: LocalDate, onOpen: (LocalDate) -> Unit) {
    val highlight = MaterialTheme.colorScheme.primaryContainer
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        week.forEach { date ->
            val workout = days[date.toEpochDay()]
            val isToday = date == today
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (workout != null) highlight else Color.Transparent,
                        RoundedCornerShape(12.dp),
                    )
                    .then(
                        if (isToday) {
                            Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), RoundedCornerShape(12.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onOpen(date) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Column(Modifier.width(48.dp)) {
                    Text(date.format(weekdayShort), style = MaterialTheme.typography.labelMedium)
                    Text(
                        date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                if (workout == null) {
                    Text("Rest", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        workout.groups.forEach { MuscleGroupChip(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthView(
    month: YearMonth,
    firstDay: java.time.DayOfWeek,
    days: Map<Long, WorkoutDay>,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val cells = CalendarMath.monthGrid(month, firstDay)
    val headers = CalendarMath.weekOf(month.atDay(1), firstDay)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            headers.forEach { d ->
                Text(
                    d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(7).forEach { row ->
            Row {
                row.forEach { date ->
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                        if (date != null) MonthCell(date, days[date.toEpochDay()], date == selected, date == today) { onSelect(date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCell(date: LocalDate, workout: WorkoutDay?, isSelected: Boolean, isToday: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val description = buildString {
        append(formatDay(date))
        if (workout != null) append(", worked out: ${workout.groups.joinToString { it.label }}")
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(if (workout != null) scheme.primaryContainer else Color.Transparent, CircleShape)
            .then(if (isSelected) Modifier.border(2.dp, scheme.primary, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday || workout != null) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) scheme.primary else scheme.onSurface,
        )
        if (workout != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                workout.groups.forEach { g -> Box(Modifier.size(5.dp).background(g.color(), CircleShape)) }
            }
        }
    }
}

/** What was done on one day: groups, focus muscles with the body figure, and each exercise. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayDetails(workout: WorkoutDay?, unit: WeightUnit) {
    if (workout == null) {
        Text("No workout logged.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            workout.groups.forEach { MuscleGroupChip(it) }
        }
        Text(
            "Focus: ${workout.focusMuscles.joinToString { it.label }}",
            style = MaterialTheme.typography.bodyMedium,
        )
        BodyFigure(
            primary = workout.focusMuscles,
            secondary = workout.supportMuscles,
            figureHeight = 140.dp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        workout.exercises.forEach { exercise ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .size(10.dp)
                        .background(exercise.group.color(), CircleShape),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(exercise.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        formatQuickRead(exercise.sets, unit),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
