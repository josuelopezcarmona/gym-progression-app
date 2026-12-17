package com.gymprogression.recorder.data.model

import java.time.LocalDate

/** A point on a progress chart: a day and a value. */
data class ChartPoint(val epochDay: Long, val value: Double)

/** The timeline buttons on the Progress tab. */
enum class Timeline(val label: String, val days: Long?) {
    WEEK("Week", 7),
    MONTH("Month", 30),
    YEAR("Year", 365),
    ALL("All", null),
    ;

    /** First day shown, or null for all time. */
    fun startDay(today: LocalDate = LocalDate.now()): Long? = days?.let { today.toEpochDay() - (it - 1) }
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

    /**
     * Overall strength: on each day something was logged, the average % change in estimated
     * one-rep max across every exercise trained so far, compared with that exercise's first session.
     * Each exercise uses its most recent session up to that day. Averaging percentages keeps a big
     * lift like the squat from drowning out smaller ones. Pass only chest, back and legs sessions.
     */
    fun overallStrength(sessions: List<LoggedSession>): List<ChartPoint> {
        val byDay = oneRepMaxByExerciseAndDay(sessions)
        val days = byDay.values.flatMap { it.keys }.distinct().sorted()
        val baseline = byDay.mapValues { (_, perDay) -> perDay.entries.minBy { it.key }.value }
        return days.map { day ->
            val changes = byDay.mapNotNull { (exercise, perDay) ->
                val latest = perDay.filterKeys { it <= day }.maxByOrNull { it.key }?.value ?: return@mapNotNull null
                val base = baseline.getValue(exercise)
                (latest / base - 1.0) * 100.0
            }
            ChartPoint(day, changes.average())
        }
    }

    private fun oneRepMaxByExerciseAndDay(sessions: List<LoggedSession>): Map<Long, Map<Long, Double>> =
        sessions.groupBy { it.exerciseId }
            .mapValues { (_, list) -> oneRepMaxByDay(list).associate { it.epochDay to it.value } }
            .filterValues { it.isNotEmpty() }

    /** Trailing average over the last [windowDays] days (by date, not by entry count). */
    fun movingAverage(points: List<ChartPoint>, windowDays: Long = 7): List<ChartPoint> {
        val sorted = points.sortedBy { it.epochDay }
        return sorted.map { point ->
            val window = sorted.filter { it.epochDay in (point.epochDay - windowDays + 1)..point.epochDay }
            ChartPoint(point.epochDay, window.map { it.value }.average())
        }
    }
}
