package com.gymprogression.recorder.data.model

import java.time.LocalDate

/** A point on a progress chart: a day and a value. */
data class ChartPoint(val epochDay: Long, val value: Double)

/** The time range buttons on the Progress tab. */
enum class Timeline(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    YTD("YTD"),
    ALL("All"),
    ;

    /**
     * First day shown, or null for all time. Week, month and year are the last 7, 30 and 365
     * days including today; YTD starts on January 1 of this year.
     */
    fun startDay(today: LocalDate = LocalDate.now()): Long? = when (this) {
        WEEK -> today.toEpochDay() - 6
        MONTH -> today.toEpochDay() - 29
        YEAR -> today.toEpochDay() - 364
        YTD -> today.withDayOfYear(1).toEpochDay()
        ALL -> null
    }
}

/** The Overall Strength Index over time, and which exercises went into it. */
data class StrengthIndex(
    /** 100 means "at baseline"; 110 means 10% stronger on average. */
    val points: List<ChartPoint>,
    val exerciseIds: Set<Long>,
)

object ProgressMath {

    /** Sessions an exercise needs (on different days) before it counts toward the strength index. */
    const val MIN_SESSIONS_PER_LIFT = 2

    /** Lifts with enough sessions needed before the strength index is shown. */
    const val MIN_LIFTS_FOR_INDEX = 2

    /** Keeps points inside the timeline. */
    fun inTimeline(points: List<ChartPoint>, timeline: Timeline, today: LocalDate = LocalDate.now()): List<ChartPoint> {
        val start = timeline.startDay(today) ?: return points
        return points.filter { it.epochDay in start..today.toEpochDay() }
    }

    /**
     * Total volume per day for one exercise: weight × reps for every set, added up (which is the
     * same as sets × reps × weight when the sets match). Several logs on one day are added together.
     */
    fun volumeByDay(sessions: List<LoggedSession>): List<ChartPoint> =
        sessions.groupBy { it.epochDay }
            .map { (day, list) -> ChartPoint(day, list.sumOf { StrengthMath.totalVolumeKg(it.sets) }) }
            .sortedBy { it.epochDay }

    /** Best Epley estimated one-rep max per day for one exercise. */
    fun oneRepMaxByDay(sessions: List<LoggedSession>): List<ChartPoint> =
        sessions.groupBy { it.epochDay }
            .map { (day, list) -> ChartPoint(day, list.maxOf { StrengthMath.bestEpleyOneRepMaxKg(it.sets) }) }
            .filter { it.value > 0.0 }
            .sortedBy { it.epochDay }

    /**
     * The Overall Strength Index, from compound lifts only (pass only those sessions).
     *
     * Each lift is normalised against its own baseline, its first session's estimated one-rep max,
     * so a 140 kg squat and a 60 kg overhead press count equally. On each training day the index is
     * 100 × the average of (latest estimated max ÷ baseline) across the lifts started so far.
     *
     * Only lifts with at least [MIN_SESSIONS_PER_LIFT] sessions count, and the index is null until
     * at least [MIN_LIFTS_FOR_INDEX] lifts qualify, since one lift or one session says little about
     * overall strength.
     */
    fun strengthIndex(
        sessions: List<LoggedSession>,
        minSessionsPerLift: Int = MIN_SESSIONS_PER_LIFT,
        minLifts: Int = MIN_LIFTS_FOR_INDEX,
    ): StrengthIndex? {
        val byLift = sessions.groupBy { it.exerciseId }
            .mapValues { (_, list) -> oneRepMaxByDay(list) }
            .filterValues { it.size >= minSessionsPerLift }
        if (byLift.size < minLifts) return null

        val baseline = byLift.mapValues { (_, points) -> points.first().value }
        val days = byLift.values.flatten().map { it.epochDay }.distinct().sorted()
        val points = days.map { day ->
            val ratios = byLift.mapNotNull { (lift, points) ->
                val latest = points.lastOrNull { it.epochDay <= day } ?: return@mapNotNull null
                latest.value / baseline.getValue(lift)
            }
            ChartPoint(day, ratios.average() * 100.0)
        }
        return StrengthIndex(points, byLift.keys)
    }

    /**
     * A 7-day rolling average for every calendar day from the first weigh-in to the last: the mean
     * of the weigh-ins in that day and the six days before it. Days with no weigh-in in their
     * window are skipped.
     */
    fun rollingAverage(points: List<ChartPoint>, windowDays: Long = 7): List<ChartPoint> {
        if (points.isEmpty()) return emptyList()
        val sorted = points.sortedBy { it.epochDay }
        return (sorted.first().epochDay..sorted.last().epochDay).mapNotNull { day ->
            val window = sorted.filter { it.epochDay in (day - windowDays + 1)..day }
            if (window.isEmpty()) null else ChartPoint(day, window.map { it.value }.average())
        }
    }
}
