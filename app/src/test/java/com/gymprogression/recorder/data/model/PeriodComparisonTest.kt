package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodComparisonTest {

    private val today = LocalDate.of(2026, 12, 24)
    private val end = today.toEpochDay()
    private val month = PeriodMath.periodsFor(Timeline.MONTH, null, today)!!
    private val bench = 1L
    private val squat = 2L

    /** A single rep, so the estimated max is the weight itself. */
    private fun single(ex: Long, day: Long, kg: Double) = LoggedSession(ex, day, 0, listOf(LiftedSet(kg, 1)))

    private fun compare(
        sessions: List<LoggedSession>,
        weighIns: List<WeighIn> = emptyList(),
        strengthIds: Set<Long> = setOf(bench, squat),
    ) = PeriodMath.compare(month, sessions, weighIns, setOf(bench, squat), strengthIds)

    @Test
    fun periodsAreAdjacentAndTheSameLength() {
        Timeline.entries.filter { it != Timeline.ALL }.forEach { timeline ->
            val pair = PeriodMath.periodsFor(timeline, null, today)!!
            assertEquals(end, pair.current.endDay)
            assertEquals(pair.current.startDay - 1, pair.previous.endDay)
            assertEquals(pair.current.days, pair.previous.days)
        }
        assertEquals(30L, month.current.days)
    }

    @Test
    fun overallNeedsTwoSeparateFourWeekPeriods() {
        assertNull(PeriodMath.periodsFor(Timeline.ALL, null, today))
        assertNull(PeriodMath.periodsFor(Timeline.ALL, end - 54, today))
        val pair = PeriodMath.periodsFor(Timeline.ALL, end - 55, today)!!
        assertEquals(Period(end - 55, end - 28), pair.previous)
        assertEquals(Period(end - 27, end), pair.current)
        assertEquals(end, PeriodMath.overallReadyDay(end - 55))
    }

    @Test
    fun strengthAveragesTheLiftsTrainedInBothPeriods() {
        val result = compare(
            listOf(
                single(bench, end - 40, 90.0), single(bench, end - 35, 100.0), single(bench, end - 5, 110.0),
                single(squat, end - 40, 200.0), single(squat, end - 3, 200.0),
            )
        )
        val strength = result.strength!!
        assertEquals(5.0, strength.percent, 1e-9)
        assertEquals(2, strength.lifts)
        // The previous line ends at its own best, the current line at the change.
        assertEquals(100.0, strength.previousLine.last().value, 1e-9)
        assertEquals(105.0, strength.currentLine.last().value, 1e-9)
        assertEquals(bench, result.topImproving!!.exerciseId)
    }

    @Test
    fun strengthLineNeverDropsWhenAWeakerLiftJoinsIn() {
        val result = compare(
            listOf(
                single(bench, end - 40, 100.0), single(squat, end - 40, 200.0),
                single(bench, end - 9, 120.0), single(squat, end - 6, 180.0), single(squat, end - 3, 200.0),
            )
        )
        assertEquals(
            listOf(ChartPoint(end - 6, 105.0), ChartPoint(end - 3, 110.0)),
            result.strength!!.currentLine.map { it.copy(value = Math.round(it.value * 1e6) / 1e6) },
        )
    }

    @Test
    fun strengthLeavesOutLiftsNotInTheIndex() {
        val sessions = listOf(
            single(bench, end - 40, 100.0), single(bench, end - 5, 110.0),
            single(squat, end - 40, 200.0), single(squat, end - 3, 100.0),
        )
        assertEquals(10.0, compare(sessions, strengthIds = setOf(bench)).strength!!.percent, 1e-9)
    }

    @Test
    fun nothingIsMadeUpWhenAPeriodIsEmpty() {
        val result = compare(listOf(single(bench, end - 5, 110.0)), listOf(WeighIn(end, 80.0)))
        assertNull(result.strength)
        assertNull(result.topImproving)
        assertNull(result.bestRecord)
        assertEquals(false, result.previous.hasWorkouts)
        assertNull(result.previous.bodyWeightKg)
        assertEquals(80.0, result.current.bodyWeightKg!!, 1e-9)
        assertNull(result.lifts.single().previousKg)
    }

    @Test
    fun totalsCountDaysSetsAndVolume() {
        val sets = listOf(LiftedSet(50.0, 10), LiftedSet(50.0, 8))
        val result = compare(
            listOf(LoggedSession(bench, end, 0, sets), LoggedSession(9L, end, 1, sets), single(squat, end - 29, 100.0)),
            listOf(WeighIn(end - 1, 80.0), WeighIn(end, 82.0)),
        )
        assertEquals(PeriodTotals(workouts = 2, sets = 5, volumeKg = 1900.0, bodyWeightKg = 81.0), result.current)
        // Exercise 9 isn't a compound lift, so it has no estimated max.
        assertEquals(setOf(bench, squat), result.lifts.map { it.exerciseId }.toSet())
    }

    @Test
    fun recordMustBeatTheWholeHistoryNotJustThePreviousPeriod() {
        val old = single(bench, end - 300, 120.0)
        assertNull(compare(listOf(old, single(bench, end - 40, 90.0), single(bench, end - 5, 110.0))).bestRecord)

        val record = compare(listOf(old, single(bench, end - 5, 126.0))).bestRecord
        assertEquals(PeriodRecord(bench, end - 5, 126.0, 120.0), record)
    }

    @Test
    fun recordCanFollowAFirstSessionInTheSamePeriod() {
        assertNotNull(compare(listOf(single(bench, end - 9, 100.0), single(bench, end - 2, 105.0))).bestRecord)
    }

    @Test
    fun aWeakerPeriodIsNegativeAndHasNoTopLift() {
        val result = compare(listOf(single(bench, end - 40, 100.0), single(bench, end - 5, 90.0)))
        assertTrue(result.strength!!.percent < 0)
        assertNull(result.topImproving)
    }

    @Test
    fun percentChangeNeedsBothValues() {
        assertNull(percentChange(null, 5.0))
        assertNull(percentChange(0.0, 5.0))
        assertEquals(-50.0, percentChange(10.0, 5.0)!!, 1e-9)
    }
}
