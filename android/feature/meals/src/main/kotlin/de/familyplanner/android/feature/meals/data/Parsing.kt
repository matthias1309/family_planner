package de.familyplanner.android.feature.meals.data

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private val TimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

internal fun LocalTime.toApiTime(): String = TimeFormat.format(this)

internal fun parseTime(value: String): LocalTime? =
    try {
        LocalTime.parse(value)
    } catch (
        @Suppress("SwallowedException") e: DateTimeParseException,
    ) {
        null
    }
