package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class WorkoutCalendarTest {

    @Test
    fun weekStartsOnTheGivenDay() {
        val week = CalendarMath.weekOf(LocalDate.of(2026, 12, 18), DayOfWeek.SUNDAY) // a Friday
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 12, 13), week.first())
        assertEquals(LocalDate.of(2026, 12, 19), week.last())
        assertEquals(LocalDate.of(2026, 12, 14), CalendarMath.weekOf(LocalDate.of(2026, 12, 18), DayOfWeek.MONDAY).first())
    }

    @Test
    fun monthGridPadsToWholeWeeks() {
        // December 2026 starts on a Tuesday and has 31 days.
        val grid = CalendarMath.monthGrid(YearMonth.of(2026, 12), DayOfWeek.SUNDAY)
        assertEquals(0, grid.size % 7)
        assertNull(grid[0])
        assertNull(grid[1])
        assertEquals(LocalDate.of(2026, 12, 1), grid[2])
        assertEquals(31, grid.count { it != null })
    }

    @Test
    fun dayListsGroupsInOrderAndFocusMuscles() {
        fun ex(group: MuscleGroup, primary: List<Muscle>, secondary: List<Muscle> = emptyList()) =
            CalendarExercise("x", group, primary, secondary, emptyList())
        val day = WorkoutDay(
            1,
            listOf(
                ex(MuscleGroup.LEGS, listOf(Muscle.QUADRICEPS), listOf(Muscle.GLUTES)),
                ex(MuscleGroup.CHEST, listOf(Muscle.CHEST), listOf(Muscle.TRICEPS)),
                ex(MuscleGroup.CHEST, listOf(Muscle.CHEST), listOf(Muscle.SHOULDERS)),
            ),
        )
        assertEquals(listOf(MuscleGroup.CHEST, MuscleGroup.LEGS), day.groups)
        assertEquals(listOf(Muscle.CHEST, Muscle.QUADRICEPS), day.focusMuscles)
        assertEquals(listOf(Muscle.GLUTES, Muscle.TRICEPS, Muscle.SHOULDERS), day.supportMuscles)
    }
}
