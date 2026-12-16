package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetInputTest {

    @Test
    fun parsesWeights() {
        assertEquals(60.0, SetInput.parseWeight("60")!!, 0.0)
        assertEquals(62.5, SetInput.parseWeight(" 62.5 ")!!, 0.0)
        assertEquals(62.5, SetInput.parseWeight("62,5")!!, 0.0)
        assertEquals(0.0, SetInput.parseWeight("0")!!, 0.0)
    }

    @Test
    fun rejectsBadWeights() {
        assertNull(SetInput.parseWeight(""))
        assertNull(SetInput.parseWeight("abc"))
        assertNull(SetInput.parseWeight("-5"))
        assertNull(SetInput.parseWeight("5000"))
    }

    @Test
    fun parsesReps() {
        assertEquals(10, SetInput.parseReps("10"))
        assertNull(SetInput.parseReps("0"))
        assertNull(SetInput.parseReps(""))
        assertNull(SetInput.parseReps("2.5"))
    }

    @Test
    fun formatsForInputWithoutTrailingZeros() {
        assertEquals("60", SetInput.formatForInput(60.0))
        assertEquals("62.5", SetInput.formatForInput(62.5))
        assertEquals("2.25", SetInput.formatForInput(2.25))
        assertEquals("132.28", SetInput.formatForInput(132.2774))
    }
}
