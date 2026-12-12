package de.familyplanner.core.error

import java.net.URI
import java.util.Locale

const val MEMBER_NAME_MAX = 40
const val DEVICE_NAME_MAX = 60

/** Trims [value] and requires 1..[max] characters; [field] is used in the German user-facing message. */
fun validatedName(
    value: String,
    field: String,
    max: Int,
): String {
    val trimmed = value.trim()
    if (trimmed.isEmpty() || trimmed.length > max) {
        throw AppException.Validation("$field muss zwischen 1 und $max Zeichen lang sein")
    }
    return trimmed
}

/** Trims [value]; blank → null. Otherwise requires ≤ [max] chars and an http(s) URL with host; fails with [message]. */
fun validatedHttpUrl(
    value: String?,
    max: Int,
    message: String,
): String? {
    val url = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (url.length > max) throw AppException.Validation(message)
    val uri = runCatching { URI(url) }.getOrNull()
    val valid = uri != null && uri.scheme?.lowercase(Locale.ROOT) in setOf("http", "https") && !uri.host.isNullOrEmpty()
    if (!valid) throw AppException.Validation(message)
    return url
}
