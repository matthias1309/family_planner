package de.familyplanner.android.feature.leisure.domain

import java.text.BreakIterator

/** Wie `take`, schneidet aber kein Zeichen (z. B. zusammengesetztes Emoji) auseinander. */
fun String.takeWhole(max: Int): String {
    if (length <= max) return this
    val characters = BreakIterator.getCharacterInstance().also { it.setText(this) }
    val end = if (characters.isBoundary(max)) max else characters.preceding(max)
    return substring(0, end)
}
