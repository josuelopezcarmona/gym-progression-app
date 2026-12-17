package com.gymprogression.recorder.data.model

/** One performed set. Weight is always in kilograms. */
data class LiftedSet(val weightKg: Double, val reps: Int)

/** Formulas used by the progress charts. Pure Kotlin so they are easy to test and reuse. */
object StrengthMath {

    /** Total volume: the sum of weight x reps over every set. This is the first chart view. */
    fun totalVolumeKg(sets: List<LiftedSet>): Double =
        sets.sumOf { it.weightKg * it.reps }

    /**
     * Estimated one-rep max using the Epley formula: weight x (1 + reps / 30).
     * A single rep returns the weight itself. Zero reps returns 0.
     */
    fun epleyOneRepMaxKg(set: LiftedSet): Double = when {
        set.reps <= 0 -> 0.0
        set.reps == 1 -> set.weightKg
        else -> set.weightKg * (1 + set.reps / 30.0)
    }

    /** The best estimated one-rep max across a day's sets. This is the second chart view. */
    fun bestEpleyOneRepMaxKg(sets: List<LiftedSet>): Double =
        sets.maxOfOrNull(::epleyOneRepMaxKg) ?: 0.0
}

/** How the latest session compares to the one before it. Positive means more. */
data class SessionDelta(val sets: Int, val reps: Int)

object SessionCompare {
    /** Difference in number of sets and in total reps between [latest] and [previous]. */
    fun compare(latest: List<LiftedSet>, previous: List<LiftedSet>): SessionDelta =
        SessionDelta(
            sets = latest.size - previous.size,
            reps = latest.sumOf { it.reps } - previous.sumOf { it.reps },
        )
}

/** One logged session of an exercise, in the order it happened. */
data class LoggedSession(
    val exerciseId: Long,
    val epochDay: Long,
    val createdAtMillis: Long,
    val sets: List<LiftedSet>,
)

/** A session that beat every earlier session of the same exercise on estimated max. */
data class PersonalBest(
    val exerciseId: Long,
    val epochDay: Long,
    val oneRepMaxKg: Double,
    val previousBestKg: Double,
)

object PersonalBests {
    /**
     * The most recent new personal best across all exercises, by Epley estimated max.
     * An exercise's first session doesn't count, since there is nothing to beat yet.
     */
    fun latest(sessions: List<LoggedSession>): PersonalBest? {
        val bestSoFar = mutableMapOf<Long, Double>()
        var latest: PersonalBest? = null
        sessions.sortedWith(compareBy({ it.epochDay }, { it.createdAtMillis })).forEach { session ->
            val best = StrengthMath.bestEpleyOneRepMaxKg(session.sets)
            val previous = bestSoFar[session.exerciseId]
            if (previous != null && best > previous + 1e-9) {
                latest = PersonalBest(session.exerciseId, session.epochDay, best, previous)
            }
            if (previous == null || best > previous) bestSoFar[session.exerciseId] = best
        }
        return latest
    }
}

object BestSet {
    /**
     * The set with the highest volume (weight x reps). Ties go to the heavier set, so with
     * bodyweight sets (0 kg) the one with the most reps wins.
     */
    fun highestVolume(sets: List<LiftedSet>): LiftedSet? =
        sets.maxWithOrNull(compareBy<LiftedSet>({ it.weightKg * it.reps }, { it.weightKg }, { it.reps }))
}
