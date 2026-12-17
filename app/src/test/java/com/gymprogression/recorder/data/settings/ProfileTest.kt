package com.gymprogression.recorder.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProfileTest {

    private val today = LocalDate.of(2026, 12, 16)

    @Test
    fun ageComesFromBirthYear() {
        assertEquals(27, Profile(birthYear = 1999).age(today))
        assertEquals(1999, Age.toBirthYear(27, today))
    }

    @Test
    fun completeNeedsHeightAndAge() {
        assertFalse(Profile(name = "Sam").isComplete)
        assertFalse(Profile(heightCm = 180.0).isComplete)
        assertTrue(Profile(heightCm = 180.0, birthYear = 1999).isComplete)
    }

    @Test
    fun convertsFeetAndInches() {
        assertEquals(180.34, Height.fromFeetInches(5, 11.0), 0.001)
        assertEquals(5 to 11, Height.toFeetInches(180.34))
        assertEquals(6 to 0, Height.toFeetInches(182.88))
    }

    @Test
    fun formatsFollowingTheUnit() {
        assertEquals("180 cm", Height.format(180.3, WeightUnit.KG))
        assertEquals("5 ft 11 in", Height.format(180.34, WeightUnit.LB))
    }

    @Test
    fun validatesRanges() {
        assertTrue(Height.isValidCm(180.0))
        assertFalse(Height.isValidCm(20.0))
        assertTrue(Age.isValid(30))
        assertFalse(Age.isValid(5))
    }
}
