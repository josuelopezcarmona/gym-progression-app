package com.gymprogression.recorder.data.model

import java.time.LocalDate

/** A run of whole days, both ends included. */
data class Period(val startDay: Long, val endDay: Long) {
    val days: Long get() = endDay - startDay + 1

    operator fun contains(epochDay: Long): Boolean = epochDay in startDay..endDay
}

/** The two periods of equal length that the Progress tab compares. */
data class PeriodPair(val previous: Period, val current: Period)

/** What was logged in one period. Null means there is nothing to report, never zero. */
data class PeriodTotals(
    /** Days with at least one logged exercise. */
    val workouts: Int,
    val sets: Int,
    val volumeKg: Double,
    /** Average of the period's weigh-ins, or null without any. */
    val bodyWeightKg: Double?,
) {
    val hasWorkouts: Boolean get() = workouts > 0
}

/** One lift's best estimated one-rep max in each period. Null when it wasn't trained then. */
data class LiftComparison(val exerciseId: Long, val previousKg: Double?, val currentKg: Double?) {
    val changePercent: Double? get() = percentChange(previousKg, currentKg)
}

/**
 * The average change in best estimated max, across the lifts trained in both periods.
 * The lines show the best max so far on each training day, where 100 is the previous period's
 * best, so the current line ends at 100 + [percent]. They start once every lift has been trained.
 */
data class StrengthChange(
    val percent: Double,
    val lifts: Int,
    val previousLine: List<ChartPoint>,
    val currentLine: List<ChartPoint>,
)

/** An estimated max in the current period that beat everything logged before it. */
data class PeriodRecord(val exerciseId: Long, val epochDay: Long, val oneRepMaxKg: Double, val previousBestKg: Double)

data class PeriodComparison(
    val periods: PeriodPair,
    val previous: PeriodTotals,
    val current: PeriodTotals,
    /** Lifts trained in either period, the most often trained first. */
    val lifts: List<LiftComparison>,
    /** Null unless at least one lift was trained in both periods. */
    val strength: StrengthChange?,
    val bestRecord: PeriodRecord?,
    /** The lift that went up the most, or null when none did. */
    val topImproving: LiftComparison?,
)

/** Change from [previous] to [current] in percent, or null when it can't be worked out. */
fun percentChange(previous: Double?, current: Double?): Double? =
    if (previous == null || current == null || previous <= 0.0) null else (current / previous - 1) * 100.0

object PeriodMath {

    /** On Overall, the first and the latest four weeks are compared. */
    const val OVERALL_DAYS = 28L

    /**
     * The periods to compare. Week, month and year pair the days on the charts with the same
     * number of days just before them. Overall pairs the first four weeks since [firstDay] with the
     * latest four; it is null until they no longer overlap, and when nothing is logged.
     */
    fun periodsFor(timeline: Timeline, firstDay: Long?, today: LocalDate): PeriodPair? {
        val end = today.toEpochDay()
        val start = timeline.startDay(today)
        if (start != null) {
            val current = Period(start, end)
            return PeriodPair(Period(start - current.days, start - 1), current)
        }
        if (firstDay == null || overallReadyDay(firstDay) > end) return null
        return PeriodPair(
            previous = Period(firstDay, firstDay + OVERALL_DAYS - 1),
            current = Period(end - OVERALL_DAYS + 1, end),
        )
    }

    /** The first day on which Overall has two separate four-week periods. */
    fun overallReadyDay(firstDay: Long): Long = firstDay + 2 * OVERALL_DAYS - 1

    /**
     * Compares two periods. [sessions] is the whole history. Estimated maxes use [compoundIds]
     * only, and the overall strength change uses [strengthIds], the lifts in the strength index.
     */
    fun compare(
        periods: PeriodPair,
        sessions: List<LoggedSession>,
        weighIns: List<WeighIn>,
        compoundIds: Set<Long>,
        strengthIds: Set<Long>,
    ): PeriodComparison {
        val maxes = sessions.filter { it.exerciseId in compoundIds }
            .groupBy { it.exerciseId }
            .mapValues { (_, list) -> ProgressMath.oneRepMaxByDay(list) }
        fun inPeriod(id: Long, period: Period) = maxes.getValue(id).filter { it.epochDay in period }

        val lifts = maxes.keys
            .associateWith { inPeriod(it, periods.previous).size + inPeriod(it, periods.current).size }
            .filterValues { it > 0 }
            .entries.sortedByDescending { it.value }
            .map { (id, _) ->
                LiftComparison(id, inPeriod(id, periods.previous).best(), inPeriod(id, periods.current).best())
            }

        return PeriodComparison(
            periods = periods,
            previous = totals(periods.previous, sessions, weighIns),
            current = totals(periods.current, sessions, weighIns),
            lifts = lifts,
            strength = strengthChange(
                lifts.filter { it.exerciseId in strengthIds && it.changePercent != null },
                periods,
                maxes,
            ),
            bestRecord = maxes.mapNotNull { (id, points) -> record(id, points, periods.current) }
                .maxByOrNull { it.oneRepMaxKg / it.previousBestKg },
            topImproving = lifts.filter { (it.changePercent ?: 0.0) > 0.0 }.maxByOrNull { it.changePercent ?: 0.0 },
        )
    }

    private fun List<ChartPoint>.best(): Double? = maxOfOrNull { it.value }

    private fun totals(period: Period, sessions: List<LoggedSession>, weighIns: List<WeighIn>): PeriodTotals {
        val logged = sessions.filter { it.epochDay in period }
        val weights = weighIns.filter { it.epochDay in period }.map { it.weightKg }
        return PeriodTotals(
            workouts = logged.map { it.epochDay }.distinct().size,
            sets = logged.sumOf { it.sets.size },
            volumeKg = logged.sumOf { StrengthMath.totalVolumeKg(it.sets) },
            bodyWeightKg = if (weights.isEmpty()) null else weights.average(),
        )
    }

    private fun strengthChange(
        shared: List<LiftComparison>,
        periods: PeriodPair,
        maxes: Map<Long, List<ChartPoint>>,
    ): StrengthChange? {
        if (shared.isEmpty()) return null
        fun line(period: Period): List<ChartPoint> {
            val byDay = shared
                .flatMap { lift ->
                    maxes.getValue(lift.exerciseId).filter { it.epochDay in period }
                        .map { Triple(it.epochDay, lift.exerciseId, it.value / (lift.previousKg ?: it.value)) }
                }
                .groupBy { it.first }
            val bestSoFar = mutableMapOf<Long, Double>()
            return byDay.keys.sorted().mapNotNull { day ->
                byDay.getValue(day).forEach { (_, id, ratio) -> bestSoFar[id] = maxOf(bestSoFar[id] ?: 0.0, ratio) }
                // Averaging fewer lifts would make the line jump when the next one joins in.
                if (bestSoFar.size < shared.size) null else ChartPoint(day, bestSoFar.values.average() * 100.0)
            }
        }
        return StrengthChange(
            percent = shared.mapNotNull { it.changePercent }.average(),
            lifts = shared.size,
            previousLine = line(periods.previous),
            currentLine = line(periods.current),
        )
    }

    /** A lift's first ever day can't be a record, since there is nothing to beat yet. */
    private fun record(exerciseId: Long, points: List<ChartPoint>, current: Period): PeriodRecord? {
        val before = points.filter { it.epochDay < current.startDay }.ifEmpty { points.take(1) }
        val toBeat = before.best() ?: return null
        val top = points.filter { it.epochDay in current }.maxByOrNull { it.value } ?: return null
        return if (top.value > toBeat + 1e-9) PeriodRecord(exerciseId, top.epochDay, top.value, toBeat) else null
    }
}
