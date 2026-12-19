package com.gymprogression.recorder.data.model

import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.components.quickRead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class WorkoutCalendarTest {

    private fun ex(name: String, group: MuscleGroup, muscles: List<Muscle>, vararg sets: Pair<Double, Int>) =
        CalendarExercise(0, 0, name, group, muscles, sets.map { LiftedSet(it.first, it.second) })

    @Test
    fun weekRunsMondayToSunday() {
        val days = WorkoutCalendar.weekDays(LocalDate.of(2026, 12, 17)) // a Thursday
        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2026, 12, 14), days.first())
        assertEquals(DayOfWeek.SUNDAY, days.last().dayOfWeek)
    }

    @Test
    fun monthGridPadsToWholeWeeks() {
        // December 2026 starts on a Tuesday and has 31 days.
        val cells = WorkoutCalendar.monthCells(YearMonth.of(2026, 12))
        assertEquals(0, cells.size % 7)
        assertNull(cells[0])
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
        assertEquals(31, cells.count { it != null })
    }

    @Test
    fun dayListsGroupsByHowMuchTheyWereTrainedAndItsMuscles() {
        val day = CalendarDay(
            1,
            listOf(
                ex("Curl", MuscleGroup.ARMS, listOf(Muscle.BICEPS), 20.0 to 10),
                ex("Bench", MuscleGroup.CHEST, listOf(Muscle.CHEST), 60.0 to 8),
                ex("Fly", MuscleGroup.CHEST, listOf(Muscle.CHEST), 15.0 to 12),
            ),
        )
        assertEquals(listOf(MuscleGroup.CHEST, MuscleGroup.ARMS), day.groups)
        assertEquals(listOf(Muscle.BICEPS, Muscle.CHEST), day.muscles)
    }

    @Test
    fun quickReadSummarisesSetsRepsAndWeight() {
        val same = ex("Bench", MuscleGroup.CHEST, emptyList(), 60.0 to 8, 60.0 to 8, 60.0 to 8)
        assertEquals("3 sets × 8 reps · 60 kg", quickRead(same, WeightUnit.KG))
        val mixed = ex("Bench", MuscleGroup.CHEST, emptyList(), 60.0 to 8, 65.0 to 6)
        assertEquals("2 sets · 14 reps · top 65 kg", quickRead(mixed, WeightUnit.KG))
        val bodyweight = ex("Pull-Up", MuscleGroup.BACK, emptyList(), 0.0 to 10)
        assertEquals("1 set × 10 reps · bodyweight", quickRead(bodyweight, WeightUnit.KG))
    }
}
