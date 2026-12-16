package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class StrengthMathTest {

    @Test
    fun totalVolumeAddsEverySet() {
        val sets = listOf(LiftedSet(60.0, 10), LiftedSet(70.0, 8), LiftedSet(80.0, 5))
        // 600 + 560 + 400
        assertEquals(1560.0, StrengthMath.totalVolumeKg(sets), 1e-9)
    }

    @Test
    fun totalVolumeOfNoSetsIsZero() {
        assertEquals(0.0, StrengthMath.totalVolumeKg(emptyList()), 0.0)
    }

    @Test
    fun epleyMatchesFormula() {
        // 100 x (1 + 10/30) = 133.33
        assertEquals(133.333, StrengthMath.epleyOneRepMaxKg(LiftedSet(100.0, 10)), 0.001)
    }

    @Test
    fun epleySingleRepIsTheWeight() {
        assertEquals(140.0, StrengthMath.epleyOneRepMaxKg(LiftedSet(140.0, 1)), 0.0)
    }

    @Test
    fun epleyZeroRepsIsZero() {
        assertEquals(0.0, StrengthMath.epleyOneRepMaxKg(LiftedSet(100.0, 0)), 0.0)
    }

    @Test
    fun bestEpleyPicksStrongestSet() {
        val sets = listOf(LiftedSet(100.0, 10), LiftedSet(120.0, 3), LiftedSet(80.0, 15))
        // 133.33, 132.0, 120.0
        assertEquals(133.333, StrengthMath.bestEpleyOneRepMaxKg(sets), 0.001)
    }

    @Test
    fun overallStrengthUsesChestBackLegsOnly() {
        val counted = MuscleGroup.entries.filter { it.countsTowardOverallStrength }
        assertEquals(listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.LEGS), counted)
    }
}
