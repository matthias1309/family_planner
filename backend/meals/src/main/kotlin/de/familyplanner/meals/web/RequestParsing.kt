package de.familyplanner.meals.web

import de.familyplanner.core.error.AppException
import java.util.UUID

/** Parses an ID from a request body; malformed IDs fail with 400 instead of a misleading 404. */
internal fun parseUuid(
    value: String,
    field: String,
): String =
    runCatching { UUID.fromString(value).toString() }
        .getOrElse { throw AppException.Validation("Ungültige Kennung '$field'") }
