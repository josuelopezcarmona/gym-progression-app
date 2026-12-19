package com.gymprogression.recorder.data.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** One exercise done on a day, summed up for the calendar. Weights in kilograms. */
data class CalendarExercise(
    val logId: Long,
    val exerciseId: Long,
    val name: String,
    val group: MuscleGroup,
    val primaryMuscles: List<Muscle>,
    val sets: List<LiftedSet>,
) {
    val setCount: Int get() = sets.size
    val totalReps: Int get() = sets.sumOf { it.reps }
    val topWeightKg: Double get() = sets.maxOfOrNull { it.weightKg } ?: 0.0

    /** When every set is the same weight and reps, e.g. 3 × 8 at 60 kg. */
    val uniform: LiftedSet? get() = sets.distinct().singleOrNull()
}

/** Everything trained on one day. */
data class CalendarDay(val epochDay: Long, val exercises: List<CalendarExercise>) {
    /** Muscle groups trained, the most-trained first. */
    val groups: List<MuscleGroup>
        get() = exercises.groupingBy { it.group }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<MuscleGroup, Int>> { it.value }.thenBy { it.key.ordinal })
            .map { it.key }

    /** The main muscles worked, in the order the exercises were logged. */
    val muscles: List<Muscle> get() = exercises.flatMap { it.primaryMuscles }.distinct()
}

object WorkoutCalendar {

    /** Groups exercises by day. [exercises] pairs each exercise with the day it was done. */
    fun byDay(exercises: List<Pair<Long, CalendarExercise>>): Map<Long, CalendarDay> =
        exercises.groupBy({ it.first }, { it.second })
            .mapValues { (day, list) -> CalendarDay(day, list) }

    /** The Monday that starts the week holding [date]. */
    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The seven days of [date]'s week, Monday to Sunday. */
    fun weekDays(date: LocalDate): List<LocalDate> = weekStart(date).let { start -> (0L..6L).map(start::plusDays) }

    /**
     * The cells of a month grid with weeks starting on Monday: null for the blank cells before
     * the 1st and after the last day, so the list length is a multiple of 7.
     */
    fun monthCells(month: YearMonth): List<LocalDate?> {
        val first = month.atDay(1)
        val leading = first.dayOfWeek.value - 1
        val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
        val cells: List<LocalDate?> = List(leading) { null } + days
        val trailing = (7 - cells.size % 7) % 7
        return cells + List(trailing) { null }
    }
}
