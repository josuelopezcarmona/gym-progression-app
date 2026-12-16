package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MuscleTest {

    @Test
    fun encodeDecodeRoundTrip() {
        val muscles = listOf(Muscle.CHEST, Muscle.LOWER_BACK, Muscle.TRICEPS)
        assertEquals("chest,lower back,triceps", Muscle.encode(muscles))
        assertEquals(muscles, Muscle.decode(Muscle.encode(muscles)))
    }

    @Test
    fun decodeSkipsBlanksAndUnknowns() {
        assertEquals(emptyList<Muscle>(), Muscle.decode(""))
        assertEquals(listOf(Muscle.LATS), Muscle.decode("lats,wings"))
    }

    @Test
    fun armsGroupHoldsArmMuscles() {
        val arms = Muscle.entries.filter { it.group == MuscleGroup.ARMS }
        assertEquals(listOf(Muscle.BICEPS, Muscle.TRICEPS, Muscle.FOREARMS), arms)
    }

    @Test
    fun sessionCompareCountsSetsAndReps() {
        val before = listOf(LiftedSet(60.0, 10), LiftedSet(60.0, 10))
        val latest = listOf(LiftedSet(62.5, 8), LiftedSet(62.5, 8), LiftedSet(62.5, 6))
        assertEquals(SessionDelta(sets = 1, reps = 2), SessionCompare.compare(latest, before))
        assertEquals(SessionDelta(sets = -1, reps = -2), SessionCompare.compare(before, latest))
    }
}
