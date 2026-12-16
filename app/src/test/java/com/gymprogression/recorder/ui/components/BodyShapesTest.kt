package com.gymprogression.recorder.ui.components

import com.gymprogression.recorder.data.model.MuscleGroup
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyShapesTest {

    @Test
    fun everyGroupHighlightsSomething() {
        MuscleGroup.entries.forEach { group ->
            val count = BodyShapes.highlighted(group, front = true).size +
                BodyShapes.highlighted(group, front = false).size
            assertTrue("$group highlights nothing", count > 0)
        }
    }

    @Test
    fun highlightedShapesExist() {
        MuscleGroup.entries.forEach { group ->
            assertTrue(BodyShapes.front.keys.containsAll(BodyShapes.highlighted(group, front = true)))
            assertTrue(BodyShapes.back.keys.containsAll(BodyShapes.highlighted(group, front = false)))
        }
    }
}
