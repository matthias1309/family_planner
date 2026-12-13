package de.familyplanner.android.feature.calendar.domain

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.schedule.validateSchedule

/** `null` = gültig (REQ-CAL-002). Ein leeres Symbol ergänzt der Server. */
fun validateEntry(draft: EntryDraft): AppError.Validation? =
    when {
        draft.title.trim().length !in 1..CalendarLimits.TITLE_MAX ->
            AppError.Validation("Titel muss zwischen 1 und ${CalendarLimits.TITLE_MAX} Zeichen lang sein")
        draft.emoji.trim().length > CalendarLimits.EMOJI_MAX ->
            AppError.Validation("Symbol darf höchstens ${CalendarLimits.EMOJI_MAX} Zeichen lang sein")
        draft.note.trim().length > CalendarLimits.NOTE_MAX ->
            AppError.Validation("Notiz darf höchstens ${CalendarLimits.NOTE_MAX} Zeichen lang sein")
        else -> validateSchedule(draft.schedule)
    }
