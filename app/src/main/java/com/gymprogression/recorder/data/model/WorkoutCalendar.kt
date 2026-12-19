package com.gymprogression.recorder.data.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** One exercise done on a calendar day, with its sets. */
data class CalendarExercise(
    val name: String,
    val group: MuscleGroup,
    val primary: List<Muscle>,
    val secondary: List<Muscle>,
    val sets: List<LiftedSet>,
)

/** Everything logged on one day. */
data class WorkoutDay(val epochDay: Long, val exercises: List<CalendarExercise>) {
    /** The muscle groups trained, in the usual order (Chest, Back, Legs, Arms, Other). */
    val groups: List<MuscleGroup> get() = exercises.map { it.group }.distinct().sortedBy { it.ordinal }

    /** The main muscles worked, most-trained first. */
    val focusMuscles: List<Muscle>
        get() = exercises.flatMap { it.primary }.groupingBy { it }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<Muscle, Int>> { it.value }.thenBy { it.key.ordinal })
            .map { it.key }

    /** Supporting muscles that aren't already a main muscle that day. */
    val supportMuscles: List<Muscle>
        get() = (exercises.flatMap { it.secondary }.distinct() - focusMuscles.toSet())
}

/** Date helpers for the workout calendar. Pure Kotlin so it can be unit tested. */
object CalendarMath {

    /** The seven days of the week containing [date], starting on [firstDay]. */
    fun weekOf(date: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
        val start = date.with(TemporalAdjusters.previousOrSame(firstDay))
        return List(7) { start.plusDays(it.toLong()) }
    }

    /**
     * The month laid out in weeks: null for the blank cells before the 1st and after the last
     * day, so the list length is a multiple of 7.
     */
    fun monthGrid(month: YearMonth, firstDay: DayOfWeek): List<LocalDate?> {
        val first = month.atDay(1)
        val leading = (first.dayOfWeek.value - firstDay.value + 7) % 7
        val days = List(month.lengthOfMonth()) { first.plusDays(it.toLong()) }
        val cells = List<LocalDate?>(leading) { null } + days
        val trailing = (7 - cells.size % 7) % 7
        return cells + List(trailing) { null }
    }
}
