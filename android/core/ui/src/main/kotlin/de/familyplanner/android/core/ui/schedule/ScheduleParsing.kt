package de.familyplanner.android.core.ui.schedule

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** ISO-Werte der API oder einer Datei (`2026-12-19`, `14:00`); `null`, sobald einer unlesbar ist. */
fun parseSchedule(
    startDate: String,
    startTime: String?,
    endDate: String?,
    endTime: String?,
): Schedule? =
    try {
        Schedule(
            startDate = LocalDate.parse(startDate),
            startTime = startTime?.let(LocalTime::parse),
            endDate = endDate?.let(LocalDate::parse),
            endTime = endTime?.let(LocalTime::parse),
        )
    } catch (
        @Suppress("SwallowedException") e: DateTimeParseException,
    ) {
        null
    }
