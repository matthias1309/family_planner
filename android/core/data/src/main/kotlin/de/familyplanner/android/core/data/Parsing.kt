package de.familyplanner.android.core.data

import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** ISO-Zeitpunkt der API; `null`, wenn er fehlt oder unlesbar ist. */
fun parseInstant(value: String?): Instant? = value?.let { parseOrNull { Instant.parse(it) } }

/** ISO-Datum der API oder einer Datei; `null`, wenn es fehlt oder unlesbar ist. */
fun parseDate(value: String?): LocalDate? = value?.let { parseOrNull { LocalDate.parse(it) } }

/** Wandelt alle Elemente um; `null`, sobald eines nicht umgewandelt werden kann (Serverfehler statt halber Liste). */
inline fun <T, R : Any> List<T>.mapAllOrNull(transform: (T) -> R?): List<R>? {
    val result = ArrayList<R>(size)
    for (item in this) result += transform(item) ?: return null
    return result
}

private inline fun <R : Any> parseOrNull(parse: () -> R): R? =
    try {
        parse()
    } catch (
        @Suppress("SwallowedException") e: DateTimeParseException,
    ) {
        null
    }
