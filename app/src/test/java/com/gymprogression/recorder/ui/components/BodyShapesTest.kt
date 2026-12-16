package com.gymprogression.recorder.ui.components

import com.gymprogression.recorder.data.model.Muscle
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyShapesTest {

    @Test
    fun everyMuscleHasAShapeOnTheFigure() {
        val allShapes = BodyShapes.front.keys + BodyShapes.back.keys
        Muscle.entries.forEach { muscle ->
            val shapes = BodyShapes.shapesFor(muscle)
            assertTrue("$muscle has no shape", shapes.isNotEmpty())
            assertTrue("$muscle points at a missing shape", allShapes.containsAll(shapes))
        }
    }
}
