package de.familyplanner.android.feature.tasks.domain

import de.familyplanner.android.feature.tasks.domain.board.limitNoteInput
import de.familyplanner.android.feature.tasks.domain.board.normalizedNote
import de.familyplanner.android.feature.tasks.domain.board.notesFor
import de.familyplanner.android.feature.tasks.domain.board.validateNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotesTest {
    private val bath = "\uD83D\uDEC1"

    @Test
    fun `REQ-TASK-029 a note is trimmed and blank input means no note`() {
        assertNull(normalizedNote(null))
        assertNull(normalizedNote(""))
        assertNull(normalizedNote("  \n"))
        assertEquals("a", normalizedNote(" a "))
        assertEquals("a\nb", normalizedNote("a\nb"))
    }

    @Test
    fun `REQ-TASK-029 a note has at most 200 UTF-16 units`() {
        assertNull(validateNote(null))
        assertNull(validateNote("a".repeat(200)))
        assertNotNull(validateNote("a".repeat(201)))
        assertNull(validateNote(bath.repeat(100)))
        assertNotNull(validateNote(bath.repeat(101)))
    }

    @Test
    fun `REQ-TASK-029 input stops at 200 units without cutting an emoji in half`() {
        assertEquals("a".repeat(199), limitNoteInput("a".repeat(199) + bath))
        assertEquals("a".repeat(200), limitNoteInput("a".repeat(201)))
        assertEquals("a".repeat(200), limitNoteInput("a".repeat(200)))
        assertEquals("", limitNoteInput(""))
    }

    @Test
    fun `REQ-TASK-029 only filled notes of selected tasks are sent`() {
        val notes = mapOf("k-1" to " Heizung ", "k-2" to "  ", "k-9" to "nicht gewählt")

        assertEquals(mapOf("k-1" to "Heizung"), notesFor(listOf("k-1", "k-2", "k-3"), notes))
    }
}
