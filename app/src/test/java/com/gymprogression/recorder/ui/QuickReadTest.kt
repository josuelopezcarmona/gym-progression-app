package com.gymprogression.recorder.ui

import com.gymprogression.recorder.data.model.LiftedSet
import com.gymprogression.recorder.data.settings.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickReadTest {

    private val lb = WeightUnit.LB.toKg(1.0)

    @Test
    fun sameSetsShowOneLine() {
        val sets = List(3) { LiftedSet(135 * lb, 10) }
        assertEquals("3 sets × 10 reps @ 135 lb", formatQuickRead(sets, WeightUnit.LB))
    }

    @Test
    fun differentSetsShowRanges() {
        val sets = listOf(LiftedSet(135 * lb, 10), LiftedSet(145 * lb, 8), LiftedSet(155 * lb, 6))
        assertEquals("3 sets · 6\u201310 reps · 135\u2013155 lb", formatQuickRead(sets, WeightUnit.LB))
    }

    @Test
    fun bodyweightSets() {
        assertEquals("1 set × 12 reps @ bodyweight", formatQuickRead(listOf(LiftedSet(0.0, 12)), WeightUnit.KG))
    }

    @Test
    fun thousands() {
        assertEquals("12.3k lb", formatThousands(12.345, WeightUnit.LB))
    }
}
