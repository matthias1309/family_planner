package de.familyplanner.tasks.board

import de.familyplanner.core.error.AppException
import de.familyplanner.core.error.validatedName
import de.familyplanner.tasks.catalog.CatalogTaskId

/** A note for the card(s) created from [catalogTaskId] in one assignment. */
data class CardNote(
    val catalogTaskId: CatalogTaskId,
    val note: String,
)

/** Blank notes count as none; otherwise 1..[NOTE_MAX] characters (REQ-TASK-029). */
internal fun validatedNote(note: String?): String? = note?.takeIf { it.isNotBlank() }?.let { validatedName(it, "Notiz", NOTE_MAX) }

/** Validated notes by catalog task; each must refer to one of [assigned] and appear only once. */
internal fun notesByTask(
    notes: List<CardNote>,
    assigned: List<CatalogTaskId>,
): Map<CatalogTaskId, String?> {
    if (notes.any { it.catalogTaskId !in assigned }) throw AppException.Validation("Notiz passt zu keiner ausgewählten Aufgabe")
    if (notes.distinctBy { it.catalogTaskId }.size != notes.size) throw AppException.Validation("Je Aufgabe ist nur eine Notiz möglich")
    return notes.associate { it.catalogTaskId to validatedNote(it.note) }
}
