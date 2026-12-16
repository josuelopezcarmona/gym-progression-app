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
