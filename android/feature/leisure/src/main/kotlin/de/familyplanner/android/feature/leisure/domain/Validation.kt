package de.familyplanner.android.feature.leisure.domain

import de.familyplanner.android.core.data.AppError
import java.net.URI

/** `null` = gültig (REQ-LEIS-001). */
fun validateIdea(draft: IdeaDraft): AppError.Validation? =
    when {
        draft.title.trim().length !in 1..LeisureLimits.TITLE_MAX ->
            AppError.Validation("Titel muss zwischen 1 und ${LeisureLimits.TITLE_MAX} Zeichen lang sein")
        draft.emoji.trim().length !in 1..LeisureLimits.EMOJI_MAX ->
            AppError.Validation("Symbol muss zwischen 1 und ${LeisureLimits.EMOJI_MAX} Zeichen lang sein")
        draft.note.trim().length > LeisureLimits.NOTE_MAX ->
            AppError.Validation("Notiz darf höchstens ${LeisureLimits.NOTE_MAX} Zeichen lang sein")
        else -> validateLink(draft.link.trim())
    }

private fun validateLink(link: String): AppError.Validation? {
    if (link.isEmpty()) return null
    if (link.length > LeisureLimits.LINK_MAX) {
        return AppError.Validation("Link darf höchstens ${LeisureLimits.LINK_MAX} Zeichen lang sein")
    }
    val uri = runCatching { URI(link) }.getOrNull()
    val isWebLink = uri?.scheme?.lowercase() in setOf("http", "https") && !uri?.host.isNullOrBlank()
    return if (isWebLink) null else AppError.Validation("Link muss mit http:// oder https:// beginnen")
}

/** `null` = gültig (REQ-LEIS-002). */
fun validateRejection(reason: String): AppError.Validation? =
    if (reason.trim().length in 1..LeisureLimits.REASON_MAX) {
        null
    } else {
        AppError.Validation("Begründung muss zwischen 1 und ${LeisureLimits.REASON_MAX} Zeichen lang sein")
    }
