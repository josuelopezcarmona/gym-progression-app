package com.gymprogression.recorder.ui

import com.gymprogression.recorder.data.model.LiftedSet
import com.gymprogression.recorder.data.settings.WeightUnit
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
private val shortDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

/** "Today", "Yesterday", or a date such as "Mon, Dec 14, 2026". */
fun formatDay(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> date.format(dayFormatter)
}

fun formatShortDay(date: LocalDate): String = date.format(shortDayFormatter)

/** "60 kg × 10, 65 kg × 8". */
fun formatSets(sets: List<LiftedSet>, unit: WeightUnit): String =
    sets.joinToString(", ") { "${unit.format(it.weightKg)} × ${it.reps}" }

/** Total volume rounded to a whole number, e.g. "1,560 kg". */
fun formatVolume(volumeKg: Double, unit: WeightUnit): String {
    val value = Math.round(unit.fromKg(volumeKg))
    return "${NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)} ${unit.symbol}"
}

/** A value already in thousands of [unit], e.g. "12.3k lb". */
fun formatThousands(thousands: Double, unit: WeightUnit): String =
    "${String.format(Locale.US, "%.1f", thousands)}k ${unit.symbol}"

/**
 * A one-line summary of an exercise's sets: "3 sets × 10 reps @ 135 lb" when every set is the
 * same, otherwise ranges such as "3 sets · 6–10 reps · 135–155 lb".
 */
fun formatQuickRead(sets: List<LiftedSet>, unit: WeightUnit): String {
    if (sets.isEmpty()) return "No sets"
    val count = if (sets.size == 1) "1 set" else "${sets.size} sets"
    val minReps = sets.minOf { it.reps }
    val maxReps = sets.maxOf { it.reps }
    val minKg = sets.minOf { it.weightKg }
    val maxKg = sets.maxOf { it.weightKg }
    val weight = when {
        maxKg <= 0.0 -> "bodyweight"
        unit.format(minKg) == unit.format(maxKg) -> unit.format(maxKg)
        else -> "${unit.format(minKg).removeSuffix(" ${unit.symbol}")}\u2013${unit.format(maxKg)}"
    }
    val repsWord = if (maxReps == 1) "rep" else "reps"
    return if (minReps == maxReps && !weight.contains('\u2013')) {
        "$count × $maxReps $repsWord @ $weight"
    } else {
        val reps = if (minReps == maxReps) "$maxReps $repsWord" else "$minReps\u2013$maxReps reps"
        "$count · $reps · $weight"
    }
}
