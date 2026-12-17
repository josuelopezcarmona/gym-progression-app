package com.gymprogression.recorder.data.settings

import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The user's profile. Age is stored as a birth year so it stays correct as years pass.
 * Height is always stored in centimetres.
 */
data class Profile(
    val name: String = "",
    val heightCm: Double? = null,
    val birthYear: Int? = null,
) {
    fun age(today: LocalDate = LocalDate.now()): Int? = birthYear?.let { today.year - it }

    /** Height and age are both filled in. */
    val isComplete: Boolean get() = heightCm != null && birthYear != null
}

/** Height conversions and input checks. */
object Height {
    const val CM_PER_INCH = 2.54
    const val MIN_CM = 50.0
    const val MAX_CM = 272.0

    fun fromFeetInches(feet: Int, inches: Double): Double = (feet * 12 + inches) * CM_PER_INCH

    /** Whole feet and the remaining inches, rounded to the nearest inch. */
    fun toFeetInches(cm: Double): Pair<Int, Int> {
        val totalInches = (cm / CM_PER_INCH).roundToInt()
        return totalInches / 12 to totalInches % 12
    }

    fun isValidCm(cm: Double): Boolean = cm in MIN_CM..MAX_CM

    /** "180 cm" or "5 ft 11 in", following the weight unit the user chose. */
    fun format(cm: Double, unit: WeightUnit): String = when (unit) {
        WeightUnit.KG -> "${cm.roundToInt()} cm"
        WeightUnit.LB -> toFeetInches(cm).let { (ft, inch) -> "$ft ft $inch in" }
    }

    fun formatCmForInput(cm: Double): String =
        if (cm % 1.0 == 0.0) cm.toInt().toString() else String.format(Locale.US, "%.1f", cm)
}

/** Age input checks. */
object Age {
    const val MIN = 10
    const val MAX = 100

    fun isValid(age: Int): Boolean = age in MIN..MAX

    fun toBirthYear(age: Int, today: LocalDate = LocalDate.now()): Int = today.year - age
}
