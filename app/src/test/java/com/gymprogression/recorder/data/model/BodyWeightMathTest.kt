package com.gymprogression.recorder.data.model

import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.screens.formatWeightChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyWeightMathTest {

    @Test
    fun changesAreFromThePreviousDayLoggedNewestFirst() {
        val list = BodyWeightMath.withChanges(
            listOf(WeighIn(3, 80.0), WeighIn(1, 81.0), WeighIn(2, 80.5)),
        )
        assertEquals(listOf(3L, 2L, 1L), list.map { it.weighIn.epochDay })
        assertEquals(-0.5, list[0].changeKg!!, 1e-9)
        assertEquals(-0.5, list[1].changeKg!!, 1e-9)
        assertNull(list[2].changeKg)
    }

    @Test
    fun bmiUsesMetres() {
        assertEquals(24.69, BodyWeightMath.bmi(80.0, 180.0)!!, 0.01)
        assertNull(BodyWeightMath.bmi(80.0, 0.0))
        assertEquals("Healthy weight", BodyWeightMath.bmiCategory(24.69))
        assertEquals("Overweight", BodyWeightMath.bmiCategory(25.0))
    }

    @Test
    fun validatesWeight() {
        assertTrue(BodyWeightMath.isValidKg(80.0))
        assertFalse(BodyWeightMath.isValidKg(5.0))
    }

    @Test
    fun formatsChange() {
        assertEquals("+0.4 kg", formatWeightChange(0.4, WeightUnit.KG))
        assertEquals("\u22121.0 lb", formatWeightChange(-0.4536, WeightUnit.LB))
        assertEquals("No change", formatWeightChange(0.01, WeightUnit.KG))
    }
}
