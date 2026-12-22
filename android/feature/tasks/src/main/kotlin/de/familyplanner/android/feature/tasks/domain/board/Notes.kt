package de.familyplanner.android.feature.tasks.domain.board

import de.familyplanner.android.core.data.AppError

/** Getrimmt; leer oder nur Leerzeichen = keine Notiz (REQ-TASK-029), wie auf dem Server. */
fun normalizedNote(note: String?): String? = note?.trim()?.takeIf { it.isNotEmpty() }

/** `null` = gültig; gezählt werden UTF-16-Einheiten wie auf dem Server. Erwartet eine normalisierte Notiz. */
fun validateNote(note: String?): AppError.Validation? =
    if (note != null && note.length > TaskLimits.NOTE_MAX) {
        AppError.Validation("Notiz darf höchstens ${TaskLimits.NOTE_MAX} Zeichen lang sein")
    } else {
        null
    }

/** Begrenzt die Eingabe, ohne ein Emoji in der Mitte seines Zeichenpaars abzuschneiden. */
fun limitNoteInput(value: String): String {
    val limited = value.take(TaskLimits.NOTE_MAX)
    return if (limited.length < value.length && limited.last().isHighSurrogate()) limited.dropLast(1) else limited
}

/** Nur ausgefüllte Notizen zu ausgewählten Aufgaben; der Server lehnt sonst die ganze Zuweisung ab (400). */
internal fun notesFor(
    catalogTaskIds: List<String>,
    notes: Map<String, String>,
): Map<String, String> = catalogTaskIds.mapNotNull { id -> normalizedNote(notes[id])?.let { id to it } }.toMap()
