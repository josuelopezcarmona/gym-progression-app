package com.gymprogression.recorder.ui.screens

import com.gymprogression.recorder.data.model.LiftComparison
import com.gymprogression.recorder.data.model.Period
import com.gymprogression.recorder.data.model.PeriodComparison
import com.gymprogression.recorder.data.model.PeriodPair
import com.gymprogression.recorder.data.model.PeriodTotals
import com.gymprogression.recorder.data.settings.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressComparisonTest {

    private val lb: (Double) -> String = { "${Math.round(it)} lb" }

    private fun comparison(previous: PeriodTotals, current: PeriodTotals, lifts: List<LiftComparison> = emptyList()) =
        PeriodComparison(PeriodPair(Period(0, 6), Period(7, 13)), previous, current, lifts, null, null, null)

    @Test
    fun metricReadsAsOneSentence() {
        val metric = Metric("Bench press e1RM", 205.0, 215.0, lb, "Not trained")
        assertEquals("▲ +10 lb (+4.9%)", metric.deltaText)
        assertEquals(
            "Bench press e1RM: 205 lb last month, 215 lb this month, up 4.9%, better",
            metric.spoken(PeriodNames.MONTH),
        )
    }

    @Test
    fun fewerIsWorse() {
        val metric = Metric("Total sets", 40.0, 30.0, { "${it.toInt()} sets" }, "No sets")
        assertEquals(Verdict.WORSE, metric.verdict)
        assertEquals("▼ \u221210 sets (\u221225.0%)", metric.deltaText)
    }

    @Test
    fun bodyWeightIsNeverGoodOrBad() {
        val metric = Metric("Average body weight", 80.0, 82.0, lb, "No weigh-ins", moreIsBetter = false)
        assertEquals(Verdict.NEUTRAL, metric.verdict)
    }

    @Test
    fun aTinyChangeIsNoChange() {
        val metric = Metric("Total sets", 10000.0, 10001.0, lb, "No sets")
        assertEquals("No change", metric.deltaText)
        assertEquals(Verdict.NEUTRAL, metric.verdict)
    }

    @Test
    fun anEmptyPeriodHasNoZeros() {
        val metrics = metricsFor(
            comparison(
                PeriodTotals(0, 0, 0.0, null), PeriodTotals(2, 8, 1000.0, null),
                listOf(LiftComparison(1, null, 100.0)),
            ),
            mapOf(1L to "Squat"), WeightUnit.KG,
        )
        assertEquals(listOf("Squat e1RM", "Workouts", "Total sets", "Total volume"), metrics.map { it.name })
        assertTrue(metrics.all { it.previous == null && it.deltaText == null })
    }

    @Test
    fun nothingLoggedMeansNoMetrics() {
        val empty = PeriodTotals(0, 0, 0.0, null)
        assertEquals(emptyList<Metric>(), metricsFor(comparison(empty, empty), emptyMap(), WeightUnit.KG))
        assertNull(Metric("x", null, 1.0, lb, "None").percent)
    }
}
