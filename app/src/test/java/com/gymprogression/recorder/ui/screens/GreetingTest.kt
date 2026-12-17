package com.gymprogression.recorder.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class GreetingTest {

    @Test
    fun followsTheTimeOfDay() {
        assertEquals("Good morning", greeting(LocalTime.of(7, 0)))
        assertEquals("Good afternoon", greeting(LocalTime.of(12, 0)))
        assertEquals("Good evening", greeting(LocalTime.of(18, 0)))
        assertEquals("Good evening", greeting(LocalTime.of(23, 59)))
    }

    @Test
    fun addsTheNameWhenSet() {
        assertEquals("Good evening, Sam", greeting(LocalTime.of(20, 0), " Sam "))
        assertEquals("Good morning", greeting(LocalTime.of(9, 0), "  "))
    }
}
