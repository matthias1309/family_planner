package de.familyplanner.android.feature.calendar.domain

import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.calendar.fakes.today
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ValidationTest {
    private val draft = EntryDraft(title = "Oma kommt", schedule = ScheduleDraft(today, participantIds = listOf("p-1")))

    private fun message(draft: EntryDraft) = validateEntry(draft)?.message

    @Test
    fun `REQ-CAL-002 title, symbol and note have limits`() {
        assertNull(message(draft.copy(title = "a".repeat(40), emoji = "b".repeat(16), note = "c".repeat(500))))
        assertEquals("Titel muss zwischen 1 und 40 Zeichen lang sein", message(draft.copy(title = "  ")))
        assertEquals("Titel muss zwischen 1 und 40 Zeichen lang sein", message(draft.copy(title = "a".repeat(41))))
        assertEquals("Symbol darf höchstens 16 Zeichen lang sein", message(draft.copy(emoji = "b".repeat(17))))
        assertEquals("Notiz darf höchstens 500 Zeichen lang sein", message(draft.copy(note = "c".repeat(501))))
    }

    @Test
    fun `REQ-CAL-002 the schedule is checked as well`() {
        val nobody = draft.copy(schedule = ScheduleDraft(today))

        assertEquals("Mindestens eine Person muss teilnehmen", message(nobody))
    }
}
