package com.gymprogression.recorder.data.model

import java.time.LocalDate

/** A point on a progress chart: a day and a value. */
data class ChartPoint(val epochDay: Long, val value: Double)

/** The time range buttons on the Progress tab. YTD runs from January 1 of this year. */
enum class Timeline(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    YTD("YTD"),
    ALL("All"),
    ;

    /** First day shown, or null for all time. Week, Month and Year are the last 7, 30 and 365 days. */
    fun startDay(today: LocalDate = LocalDate.now()): Long? = when (this) {
        WEEK -> today.toEpochDay() - 6
        MONTH -> today.toEpochDay() - 29
        YEAR -> today.toEpochDay() - 364
        YTD -> today.withDayOfYear(1).toEpochDay()
        ALL -> null
    }
}

object ProgressMath {

    /** Keeps points inside the timeline. */
    fun inTimeline(points: List<ChartPoint>, timeline: Timeline, today: LocalDate = LocalDate.now()): List<ChartPoint> {
        val start = timeline.startDay(today) ?: return points
        return points.filter { it.epochDay in start..today.toEpochDay() }
    }

    /** Total volume per day for one exercise (several logs on one day are added together). */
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

    /** Exercises need this many days logged before they count toward the Strength Index. */
    const val MIN_SESSIONS_FOR_INDEX = 2

    /**
     * Strength Index: 100 means "where you started". Each exercise is normalized against its own
     * baseline (the estimated one-rep max of its first session), so a big lift like the squat
     * doesn't drown out smaller ones. On each day, the index is 100 × the average of
     * (latest estimated max ÷ baseline) over the exercises started by then; 110 means 10% stronger
     * on average.
     *
     * Only exercises with at least [MIN_SESSIONS_FOR_INDEX] days logged are used, and the result is
     * empty unless there are at least two points, so no index is shown without enough history.
     * Pass only the sessions of the exercises to include (compound chest, back and legs lifts).
     */
    fun strengthIndex(sessions: List<LoggedSession>): List<ChartPoint> {
        val byDay = oneRepMaxByExerciseAndDay(sessions).filterValues { it.size >= MIN_SESSIONS_FOR_INDEX }
        val days = byDay.values.flatMap { it.keys }.distinct().sorted()
        if (days.size < 2) return emptyList()
        val baseline = byDay.mapValues { (_, perDay) -> perDay.entries.minBy { it.key }.value }
        return days.map { day ->
            val ratios = byDay.mapNotNull { (exercise, perDay) ->
                val latest = perDay.filterKeys { it <= day }.maxByOrNull { it.key }?.value ?: return@mapNotNull null
                latest / baseline.getValue(exercise)
            }
            ChartPoint(day, 100.0 * ratios.average())
        }
    }

    private fun oneRepMaxByExerciseAndDay(sessions: List<LoggedSession>): Map<Long, Map<Long, Double>> =
        sessions.groupBy { it.exerciseId }
            .mapValues { (_, list) -> oneRepMaxByDay(list).associate { it.epochDay to it.value } }
            .filterValues { it.isNotEmpty() }

    /**
     * Rolling average: for each weigh-in, the average of all weigh-ins in the seven calendar days
     * ending that day (that day and the six before it), by date rather than by entry count.
     */
    fun movingAverage(points: List<ChartPoint>, windowDays: Long = 7): List<ChartPoint> {
        val sorted = points.sortedBy { it.epochDay }
        return sorted.map { point ->
            val window = sorted.filter { it.epochDay in (point.epochDay - windowDays + 1)..point.epochDay }
            ChartPoint(point.epochDay, window.map { it.value }.average())
        }
    }
}
