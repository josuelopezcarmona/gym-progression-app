package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressMathTest {

    private fun session(exercise: Long, day: Long, weight: Double, reps: Int, group: MuscleGroup = MuscleGroup.CHEST) =
        ExerciseSession(exercise, group, day, listOf(LiftedSet(weight, reps)))

    @Test
    fun rangeStartCountsTodayAsOneOfTheDays() {
        assertEquals(94L, TimeRange.WEEK.startDay(100))
        assertEquals(71L, TimeRange.MONTH.startDay(100))
        assertNull(TimeRange.ALL.startDay(100))
    }

    @Test
    fun exerciseSeriesMergesLogsOnTheSameDay() {
        val sessions = listOf(
            session(1, 10, 100.0, 5),
            session(1, 10, 110.0, 1),
            session(1, 5, 90.0, 10),
        )
        val volume = ProgressMath.exerciseSeries(sessions, ExerciseMetric.VOLUME)
        assertEquals(listOf(5L, 10L), volume.map { it.epochDay })
        assertEquals(900.0, volume[0].value, 1e-9)
        assertEquals(610.0, volume[1].value, 1e-9)

        val max = ProgressMath.exerciseSeries(sessions, ExerciseMetric.ESTIMATED_MAX)
        // 100 x 5 by Epley is 116.67, which beats the 110 single.
        assertEquals(100.0 * (1 + 5 / 30.0), max[1].value, 1e-9)
    }

    @Test
    fun overallStrengthAveragesEachExerciseAgainstItsFirstSession() {
        val sessions = listOf(
            session(1, 1, 100.0, 1),
            session(1, 2, 110.0, 1), // bench +10%
            session(2, 3, 200.0, 1, MuscleGroup.LEGS), // squat starts, 0%
            session(2, 4, 230.0, 1, MuscleGroup.LEGS), // squat +15%
        )
        val points = ProgressMath.overallStrengthSeries(sessions)
        assertEquals(listOf(1L, 2L, 3L, 4L), points.map { it.epochDay })
        assertEquals(0.0, points[0].value, 1e-9)
        assertEquals(10.0, points[1].value, 1e-9)
        // A new exercise starts at 0%, so the average halves instead of jumping.
        assertEquals(5.0, points[2].value, 1e-9)
        assertEquals(12.5, points[3].value, 1e-9)
    }

    @Test
    fun overallStrengthIgnoresArmsOtherAndBodyweightSets() {
        val sessions = listOf(
            session(1, 1, 20.0, 10, MuscleGroup.ARMS),
            session(2, 1, 0.0, 12, MuscleGroup.BACK),
            session(3, 2, 50.0, 10, MuscleGroup.OTHER),
        )
        assertTrue(ProgressMath.overallStrengthSeries(sessions).isEmpty())
    }

    @Test
    fun changeUsesTheLastPointBeforeTheRange() {
        val points = listOf(ChartPoint(1, 80.0), ChartPoint(50, 82.0), ChartPoint(60, 79.0))
        assertEquals(-3.0, ProgressMath.changeOverRange(points, 55)!!, 1e-9)
        assertEquals(-1.0, ProgressMath.changeOverRange(points, null)!!, 1e-9)
        assertEquals(-1.0, ProgressMath.changeOverRange(points, 0)!!, 1e-9)
    }

    @Test
    fun changeIsNullWithoutSomethingToCompare() {
        assertNull(ProgressMath.changeOverRange(listOf(ChartPoint(10, 80.0)), null))
        assertNull(ProgressMath.changeOverRange(listOf(ChartPoint(10, 80.0)), 20))
        assertNull(ProgressMath.changeOverRange(emptyList(), null))
    }
}
