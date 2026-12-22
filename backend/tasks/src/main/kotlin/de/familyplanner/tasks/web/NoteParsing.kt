package de.familyplanner.tasks.web

import de.familyplanner.core.error.AppException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Reads `note` of a note body. The key must be present, so `{}` never clears a note; explicit `null` does. */
internal fun noteOf(body: JsonObject): String? {
    val value = body["note"] ?: throw AppException.Validation("Notiz fehlt")
    if (value is JsonNull) return null
    if (value !is JsonPrimitive || !value.isString) throw AppException.Validation("Ungültige Notiz")
    return value.content
}
