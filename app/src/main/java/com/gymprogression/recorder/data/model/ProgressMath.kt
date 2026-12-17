package com.gymprogression.recorder.data.model

/** The time window a chart shows. [days] is null for all time. */
enum class TimeRange(val label: String, val days: Long?) {
    WEEK("Week", 7),
    MONTH("Month", 30),
    YEAR("Year", 365),
    ALL("All", null);

    /** The first day shown, counting today as one of the [days]. Null for all time. */
    fun startDay(todayEpochDay: Long): Long? = days?.let { todayEpochDay - it + 1 }
}

/** What a single exercise's chart plots for each day it was trained. */
enum class ExerciseMetric(val label: String) {
    ESTIMATED_MAX("Est. 1RM"),
    VOLUME("Volume"),
}

/** One point on a chart. [value] is in kilograms, or a percentage for overall strength. */
data class ChartPoint(val epochDay: Long, val value: Double)

/** One exercise's session for the charts, with the group it belongs to. */
data class ExerciseSession(
    val exerciseId: Long,
    val group: MuscleGroup,
    val epochDay: Long,
    val sets: List<LiftedSet>,
)

/** Pure Kotlin chart maths for the Progress tab. */
object ProgressMath {

    /**
     * One point per day an exercise was trained. With two logs on the same day, volume adds up
     * and estimated max takes the best set.
     */
    fun exerciseSeries(sessions: List<ExerciseSession>, metric: ExerciseMetric): List<ChartPoint> =
        sessions.groupBy { it.epochDay }
            .map { (day, daySessions) ->
                val sets = daySessions.flatMap { it.sets }
                val value = when (metric) {
                    ExerciseMetric.VOLUME -> StrengthMath.totalVolumeKg(sets)
                    ExerciseMetric.ESTIMATED_MAX -> StrengthMath.bestEpleyOneRepMaxKg(sets)
                }
                ChartPoint(day, value)
            }
            .sortedBy { it.epochDay }

    /**
     * Overall strength, as the average percentage change in estimated max across chest, back and
     * legs exercises. Each exercise is measured against its own first session, so adding a new
     * exercise doesn't make the line jump. Each exercise counts with its latest session up to that
     * day. Exercises with no weight (bodyweight-only sets) are left out, as they have no max.
     * The line starts at 0% on the first day.
     */
    fun overallStrengthSeries(sessions: List<ExerciseSession>): List<ChartPoint> {
        val counted = sessions.filter { it.group.countsTowardOverallStrength }
        val byDay = counted.groupBy { it.epochDay }.toSortedMap()
        val first = mutableMapOf<Long, Double>()
        val latest = mutableMapOf<Long, Double>()
        val points = mutableListOf<ChartPoint>()
        byDay.forEach { (day, daySessions) ->
            daySessions.groupBy { it.exerciseId }.forEach { (exerciseId, list) ->
                val max = StrengthMath.bestEpleyOneRepMaxKg(list.flatMap { it.sets })
                if (max <= 0.0) return@forEach
                if (exerciseId !in first) first[exerciseId] = max
                latest[exerciseId] = max
            }
            if (first.isNotEmpty()) {
                val average = first.keys.map { id -> latest.getValue(id) / first.getValue(id) - 1.0 }.average()
                points += ChartPoint(day, average * 100.0)
            }
        }
        return points
    }

    /** The points from [startDay] on. All of them when [startDay] is null. */
    fun inRange(points: List<ChartPoint>, startDay: Long?): List<ChartPoint> =
        if (startDay == null) points else points.filter { it.epochDay >= startDay }

    /**
     * How much the value moved over the range: the last point minus the last point before the
     * range starts, or minus the first point in the range when there is nothing earlier.
     * Null when there is no point in the range, or only one with nothing before it.
     */
    fun changeOverRange(points: List<ChartPoint>, startDay: Long?): Double? {
        val shown = inRange(points, startDay)
        val last = shown.lastOrNull() ?: return null
        val before = startDay?.let { start -> points.lastOrNull { it.epochDay < start } }
        val baseline = before ?: shown.first().takeIf { shown.size > 1 } ?: return null
        return last.value - baseline.value
    }
}
