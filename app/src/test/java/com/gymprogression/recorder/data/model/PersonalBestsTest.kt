package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonalBestsTest {

    private fun session(exercise: Long, day: Long, weight: Double, reps: Int, at: Long = 0) =
        LoggedSession(exercise, day, at, listOf(LiftedSet(weight, reps)))

    @Test
    fun firstSessionIsNotABest() {
        assertNull(PersonalBests.latest(listOf(session(1, 10, 100.0, 5))))
    }

    @Test
    fun findsTheMostRecentBest() {
        val best = PersonalBests.latest(
            listOf(
                session(1, 1, 100.0, 5),
                session(1, 2, 105.0, 5), // bench best
                session(2, 1, 140.0, 5),
                session(2, 3, 150.0, 5), // squat best, most recent
                session(1, 4, 90.0, 5), // not a best
            )
        )!!
        assertEquals(2L, best.exerciseId)
        assertEquals(3L, best.epochDay)
        assertEquals(StrengthMath.epleyOneRepMaxKg(LiftedSet(150.0, 5)), best.oneRepMaxKg, 1e-9)
        assertEquals(StrengthMath.epleyOneRepMaxKg(LiftedSet(140.0, 5)), best.previousBestKg, 1e-9)
    }

    @Test
    fun equallingABestDoesNotCount() {
        assertNull(PersonalBests.latest(listOf(session(1, 1, 100.0, 5), session(1, 2, 100.0, 5))))
    }

    @Test
    fun orderIsByDateNotListOrder() {
        val best = PersonalBests.latest(listOf(session(1, 5, 110.0, 5), session(1, 1, 100.0, 5)))!!
        assertEquals(5L, best.epochDay)
    }
}

class BestSetTest {

    @Test
    fun picksHighestVolume() {
        val sets = listOf(LiftedSet(100.0, 5), LiftedSet(80.0, 8), LiftedSet(90.0, 6))
        // 500, 640, 540
        assertEquals(LiftedSet(80.0, 8), BestSet.highestVolume(sets))
    }

    @Test
    fun tiesGoToTheHeavierSet() {
        assertEquals(LiftedSet(100.0, 6), BestSet.highestVolume(listOf(LiftedSet(60.0, 10), LiftedSet(100.0, 6))))
    }

    @Test
    fun bodyweightPicksMostReps() {
        assertEquals(LiftedSet(0.0, 15), BestSet.highestVolume(listOf(LiftedSet(0.0, 12), LiftedSet(0.0, 15))))
    }

    @Test
    fun noSetsGivesNull() {
        assertNull(BestSet.highestVolume(emptyList()))
    }
}
