package com.gymprogression.recorder.data.model

import com.gymprogression.recorder.ui.screens.formatPercent
import com.gymprogression.recorder.ui.screens.formatThousandLb
import com.gymprogression.recorder.ui.screens.kgToThousandLb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ProgressMathTest {

    private fun s(ex: Long, day: Long, vararg sets: Pair<Double, Int>) =
        LoggedSession(ex, day, 0, sets.map { LiftedSet(it.first, it.second) })

    @Test
    fun volumeAddsEverySetAndSameDayLogs() {
        // 3 sets x 10 reps x 100 kg = 3000, plus a second log that day of 1 x 5 x 60 = 300.
        val points = ProgressMath.volumeByDay(
            listOf(s(1, 2, 100.0 to 10, 100.0 to 10, 100.0 to 10), s(1, 1, 50.0 to 10), s(1, 2, 60.0 to 5))
        )
        assertEquals(listOf(ChartPoint(1, 500.0), ChartPoint(2, 3300.0)), points)
    }

    @Test
    fun volumeIsShownInThousandsOfPounds() {
        // 1000 lb is 453.59237 kg.
        assertEquals(1.0, kgToThousandLb(453.59237), 1e-9)
        assertEquals("12.4k lb", formatThousandLb(12.37))
    }

    @Test
    fun oneRepMaxTakesBestOfTheDay() {
        val points = ProgressMath.oneRepMaxByDay(listOf(s(1, 1, 100.0 to 1, 90.0 to 1)))
        assertEquals(100.0, points.single().value, 1e-9)
    }

    @Test
    fun strengthIndexNormalisesEachLiftAgainstItsBaseline() {
        val index = ProgressMath.strengthIndex(
            listOf(
                s(1, 1, 100.0 to 1), // bench baseline 100
                s(2, 2, 200.0 to 1), // squat baseline 200
                s(1, 3, 110.0 to 1), // bench 110%
                s(2, 4, 220.0 to 1), // squat 110%
            )
        )
        assertNotNull(index)
        val points = index!!.points
        assertEquals(listOf(1L, 2L, 3L, 4L), points.map { it.epochDay })
        assertEquals(100.0, points[0].value, 1e-9)
        assertEquals(100.0, points[1].value, 1e-9)
        assertEquals(105.0, points[2].value, 1e-9) // (110 + 100) / 2
        assertEquals(110.0, points[3].value, 1e-9)
        assertEquals(setOf(1L, 2L), index.exerciseIds)
    }

    @Test
    fun strengthIndexNeedsEnoughHistory() {
        // Only one lift.
        assertNull(ProgressMath.strengthIndex(listOf(s(1, 1, 100.0 to 1), s(1, 2, 105.0 to 1))))
        // Two lifts, but the squat has a single session, so it doesn't count yet.
        assertNull(
            ProgressMath.strengthIndex(listOf(s(1, 1, 100.0 to 1), s(1, 2, 105.0 to 1), s(2, 3, 200.0 to 1)))
        )
        // Bodyweight-only sets have no max and don't count.
        assertNull(
            ProgressMath.strengthIndex(
                listOf(s(1, 1, 100.0 to 1), s(1, 2, 105.0 to 1), s(2, 1, 0.0 to 10), s(2, 2, 0.0 to 12))
            )
        )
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
    fun yearToDateStartsOnJanuaryFirst() {
        val today = LocalDate.of(2026, 3, 5)
        assertEquals(LocalDate.of(2026, 1, 1).toEpochDay(), Timeline.YTD.startDay(today))
        val points = listOf(ChartPoint(LocalDate.of(2025, 12, 31).toEpochDay(), 1.0), ChartPoint(LocalDate.of(2026, 1, 1).toEpochDay(), 2.0))
        assertEquals(listOf(2.0), ProgressMath.inTimeline(points, Timeline.YTD, today).map { it.value })
    }

    @Test
    fun rollingAverageCoversEveryDayAndUsesTheLastSevenDays() {
        val avg = ProgressMath.rollingAverage(listOf(ChartPoint(1, 80.0), ChartPoint(3, 82.0), ChartPoint(10, 90.0)))
        val byDay = avg.associate { it.epochDay to it.value }
        assertEquals(80.0, byDay.getValue(1), 1e-9)
        assertEquals(80.0, byDay.getValue(2), 1e-9) // only day 1 in the window
        assertEquals(81.0, byDay.getValue(3), 1e-9)
        assertEquals(82.0, byDay.getValue(8), 1e-9) // days 2..8: only day 3
        assertEquals(82.0, byDay.getValue(9), 1e-9) // days 3..9: only day 3
        assertEquals(90.0, byDay.getValue(10), 1e-9) // days 4..10: only day 10
        assertEquals((1L..10L).toList(), avg.map { it.epochDay })
    }

    @Test
    fun rollingAverageSkipsDaysWithNothingInTheWindow() {
        val avg = ProgressMath.rollingAverage(listOf(ChartPoint(1, 80.0), ChartPoint(20, 90.0)))
        // Days 8..19 have no weigh-in in their 7-day window.
        assertEquals((1L..7L).toList() + 20L, avg.map { it.epochDay })
    }
}

class FormatPercentTest {
    @Test
    fun formatsSigns() {
        assertEquals("+5.0%", formatPercent(4.96))
        assertEquals("\u22122.3%", formatPercent(-2.34))
        assertEquals("0.0%", formatPercent(0.01))
    }
}
