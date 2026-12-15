package com.gymprogression.recorder.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class WeightUnitTest {

    @Test
    fun kgIsUnchanged() {
        assertEquals(60.0, WeightUnit.KG.fromKg(60.0), 0.0)
        assertEquals(60.0, WeightUnit.KG.toKg(60.0), 0.0)
    }

    @Test
    fun convertsKgToLb() {
        assertEquals(220.462, WeightUnit.LB.fromKg(100.0), 0.001)
    }

    @Test
    fun convertsLbToKg() {
        assertEquals(102.058, WeightUnit.LB.toKg(225.0), 0.001)
    }

    @Test
    fun roundTripKeepsValue() {
        val kg = 82.5
        assertEquals(kg, WeightUnit.LB.toKg(WeightUnit.LB.fromKg(kg)), 1e-9)
    }

    @Test
    fun formatsForDisplay() {
        assertEquals("100 kg", WeightUnit.KG.format(100.0))
        assertEquals("82.5 kg", WeightUnit.KG.format(82.5))
        assertEquals("220.5 lb", WeightUnit.LB.format(100.0))
    }
}
