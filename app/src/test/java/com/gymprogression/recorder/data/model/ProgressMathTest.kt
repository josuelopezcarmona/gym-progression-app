package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProgressMathTest {

    private fun s(ex: Long, day: Long, vararg sets: Pair<Double, Int>) =
        LoggedSession(ex, day, 0, sets.map { LiftedSet(it.first, it.second) })

    @Test
    fun volumeAddsSameDayLogs() {
        val points = ProgressMath.volumeByDay(listOf(s(1, 2, 100.0 to 5), s(1, 1, 50.0 to 10), s(1, 2, 60.0 to 10)))
        assertEquals(listOf(ChartPoint(1, 500.0), ChartPoint(2, 1100.0)), points)
    }

    @Test
    fun oneRepMaxTakesBestOfTheDay() {
        val points = ProgressMath.oneRepMaxByDay(listOf(s(1, 1, 100.0 to 1, 90.0 to 1)))
        assertEquals(100.0, points.single().value, 1e-9)
    }

    @Test
    fun strengthIndexNormalizesEachExerciseAgainstItsBaseline() {
        val points = ProgressMath.strengthIndex(
            listOf(
                s(1, 1, 100.0 to 1), // bench baseline 100
                s(2, 2, 200.0 to 1), // squat baseline 200
                s(1, 3, 110.0 to 1), // bench 1.10
                s(2, 4, 200.0 to 1), // squat 1.00
            )
        )
        assertEquals(listOf(1L, 2L, 3L, 4L), points.map { it.epochDay })
        assertEquals(100.0, points[0].value, 1e-9)
        assertEquals(100.0, points[1].value, 1e-9)
        assertEquals(105.0, points[2].value, 1e-9) // (1.10 + 1.00) / 2
        assertEquals(105.0, points[3].value, 1e-9)
    }

    @Test
    fun strengthIndexIgnoresExercisesWithOneSession() {
        val points = ProgressMath.strengthIndex(
            listOf(s(1, 1, 100.0 to 1), s(1, 5, 120.0 to 1), s(2, 3, 50.0 to 1))
        )
        assertEquals(listOf(1L, 5L), points.map { it.epochDay })
        assertEquals(120.0, points.last().value, 1e-9)
    }

    @Test
    fun strengthIndexNeedsEnoughHistory() {
        assertEquals(emptyList<ChartPoint>(), ProgressMath.strengthIndex(emptyList()))
        assertEquals(emptyList<ChartPoint>(), ProgressMath.strengthIndex(listOf(s(1, 1, 100.0 to 1))))
        // Two logs on the same day are still one session.
        assertEquals(emptyList<ChartPoint>(), ProgressMath.strengthIndex(listOf(s(1, 1, 100.0 to 1), s(1, 1, 105.0 to 1))))
    }

    @Test
    fun yearToDateStartsOnJanuaryFirst() {
        val today = LocalDate.of(2026, 3, 10)
        assertEquals(LocalDate.of(2026, 1, 1).toEpochDay(), Timeline.YTD.startDay(today))
        val points = listOf(ChartPoint(LocalDate.of(2025, 12, 31).toEpochDay(), 1.0), ChartPoint(LocalDate.of(2026, 1, 1).toEpochDay(), 2.0))
        assertEquals(listOf(2.0), ProgressMath.inTimeline(points, Timeline.YTD, today).map { it.value })
    }

    @Test
    fun timelineKeepsRecentDays() {
        val today = LocalDate.of(2026, 12, 16)
        val t = today.toEpochDay()
        val points = listOf(ChartPoint(t - 10, 1.0), ChartPoint(t - 6, 2.0), ChartPoint(t, 3.0))
        assertEquals(listOf(2.0, 3.0), ProgressMath.inTimeline(points, Timeline.WEEK, today).map { it.value })
        assertEquals(3, ProgressMath.inTimeline(points, Timeline.ALL, today).size)
    }

    @Test
    fun movingAverageUsesTheLastSevenDays() {
        val avg = ProgressMath.movingAverage(listOf(ChartPoint(1, 80.0), ChartPoint(3, 82.0), ChartPoint(10, 90.0)))
        assertEquals(80.0, avg[0].value, 1e-9)
        assertEquals(81.0, avg[1].value, 1e-9)
        assertEquals(90.0, avg[2].value, 1e-9) // day 1 and 3 are outside days 4..10
    }
}

class FormatPercentTest {
    @Test
    fun formatsSigns() {
        assertEquals("+5.0%", com.gymprogression.recorder.ui.screens.formatPercent(4.96))
        assertEquals("\u22122.3%", com.gymprogression.recorder.ui.screens.formatPercent(-2.34))
        assertEquals("0.0%", com.gymprogression.recorder.ui.screens.formatPercent(0.01))
    }
}
