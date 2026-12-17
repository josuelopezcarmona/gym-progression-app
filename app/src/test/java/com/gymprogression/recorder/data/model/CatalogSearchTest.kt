package com.gymprogression.recorder.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogSearchTest {

    private fun ex(name: String, primary: List<Muscle>, secondary: List<Muscle> = emptyList()) =
        CatalogExercise(id = name, name = name, primary = primary, secondary = secondary, equipment = "")

    private val pushUp = ex("Push-Up", listOf(Muscle.CHEST), listOf(Muscle.SHOULDERS, Muscle.TRICEPS))
    private val closeGrip = ex("Close-Grip Press", listOf(Muscle.TRICEPS), listOf(Muscle.CHEST, Muscle.SHOULDERS))
    private val curl = ex("Barbell Curl", listOf(Muscle.BICEPS), listOf(Muscle.FOREARMS))
    private val squat = ex("Back Squat", listOf(Muscle.QUADRICEPS), listOf(Muscle.GLUTES))
    private val catalog = listOf(curl, closeGrip, squat, pushUp)

    @Test
    fun mainFocusRanksFirstInAGroup() {
        // Both use chest, but push-ups focus on it, so they come first.
        assertEquals(listOf(pushUp, closeGrip), CatalogSearch.search(catalog, "", MuscleGroup.CHEST))
        // Both arm exercises focus on an arm muscle, so they tie and sort A to Z; push-ups only use triceps as support.
        assertEquals(listOf(curl, closeGrip, pushUp), CatalogSearch.search(catalog, "", MuscleGroup.ARMS))
    }

    @Test
    fun groupFilterLeavesOutUnrelatedExercises() {
        val legs = CatalogSearch.search(catalog, "", MuscleGroup.LEGS)
        assertEquals(listOf(squat), legs)
    }

    @Test
    fun noGroupShowsEverythingAlphabetically() {
        assertEquals(listOf(squat, curl, closeGrip, pushUp), CatalogSearch.search(catalog, "", null))
    }

    @Test
    fun searchMatchesAllWordsIgnoringCase() {
        assertEquals(listOf(curl), CatalogSearch.search(catalog, "bar CURL", null))
        assertTrue(CatalogSearch.search(catalog, "deadlift", null).isEmpty())
    }

    @Test
    fun namesStartingWithTheSearchComeFirst() {
        val a = ex("Squat Jump", listOf(Muscle.QUADRICEPS))
        val b = ex("Back Squat", listOf(Muscle.QUADRICEPS))
        assertEquals(listOf(a, b), CatalogSearch.search(listOf(b, a), "squat", MuscleGroup.LEGS))
    }

    @Test
    fun mainGroupComesFromTheFirstPrimaryMuscle() {
        assertEquals(MuscleGroup.ARMS, closeGrip.mainGroup)
        assertFalse(CatalogSearch.tierFor(squat, MuscleGroup.CHEST) != null)
    }

    @Test
    fun onlyMainMuscleAndNextTwoCount() {
        // Catalog order is alphabetical: calves, glutes, hamstrings. Glutes and hamstrings are used
        // more than calves, so they are the two that count.
        val hackSquat = ex("Hack Squat", listOf(Muscle.QUADRICEPS), listOf(Muscle.CALVES, Muscle.GLUTES, Muscle.HAMSTRINGS))
        assertEquals(listOf(Muscle.QUADRICEPS, Muscle.GLUTES, Muscle.HAMSTRINGS), hackSquat.categoryMuscles)
        assertEquals(0, CatalogSearch.tierFor(hackSquat, MuscleGroup.LEGS))
        assertEquals(null, CatalogSearch.tierFor(hackSquat, MuscleGroup.OTHER))
    }

    @Test
    fun fourthMuscleIsIgnored() {
        val deadlift = ex(
            "Deadlift",
            listOf(Muscle.LOWER_BACK),
            listOf(Muscle.FOREARMS, Muscle.GLUTES, Muscle.HAMSTRINGS, Muscle.QUADRICEPS),
        )
        // Lower back, glutes, quads count; hamstrings and forearms don't.
        assertEquals(listOf(Muscle.LOWER_BACK, Muscle.GLUTES, Muscle.QUADRICEPS), deadlift.categoryMuscles)
        assertEquals(null, CatalogSearch.tierFor(deadlift, MuscleGroup.ARMS))
    }

    @Test
    fun secondAndThirdMusclesRankInOrder() {
        val a = ex("A Row", listOf(Muscle.MIDDLE_BACK), listOf(Muscle.BICEPS, Muscle.LATS)) // biceps is 3rd
        val b = ex("B Dip", listOf(Muscle.CHEST), listOf(Muscle.TRICEPS)) // triceps is 2nd
        assertEquals(listOf(b, a), CatalogSearch.search(listOf(a, b), "", MuscleGroup.ARMS))
    }
}
