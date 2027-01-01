package de.familyplanner.tasks.board

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.Actor
import de.familyplanner.tasks.catalog.CatalogTaskId
import de.familyplanner.tasks.fakes.TasksFixture
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotesTest {
    private val fixture = TasksFixture()
    private val board = fixture.board
    private val notes = fixture.notes

    private val first = CatalogTaskId("first")
    private val second = CatalogTaskId("second")

    private fun stored(card: TaskCard) = checkNotNull(fixture.cardRepository.cards[card.id])

    private suspend fun assignWithNote(
        child: Actor,
        note: String,
    ): TaskCard {
        val task = fixture.catalogTask()
        return board.assign(child.id, listOf(task.id), notes = listOf(CardNote(task.id, note))).single()
    }

    @Test
    fun `REQ-TASK-029 blank note counts as none, text is trimmed`() {
        assertNull(validatedNote(null))
        assertNull(validatedNote("   "))
        assertEquals("Heizung", validatedNote(" Heizung "))
    }

    @Test
    fun `REQ-TASK-029 line breaks inside a note are kept`() {
        assertEquals("Heizung\nund Fensterbank", validatedNote("Heizung\nund Fensterbank\n"))
    }

    @Test
    fun `REQ-TASK-029 200 characters pass, 201 are rejected`() {
        assertEquals("x".repeat(NOTE_MAX), validatedNote("x".repeat(200)))
        assertFailsWith<AppException.Validation> { validatedNote("x".repeat(201)) }
    }

    @Test
    fun `REQ-TASK-029 note for a task that is not assigned is rejected`() {
        assertFailsWith<AppException.Validation> { notesByTask(listOf(CardNote(second, "Heizung")), listOf(first)) }
    }

    @Test
    fun `REQ-TASK-029 two notes for one task are rejected`() {
        assertFailsWith<AppException.Validation> {
            notesByTask(listOf(CardNote(first, "Heizung"), CardNote(first, "Fenster")), listOf(first))
        }
    }

    @Test
    fun `REQ-TASK-029 note lands only on its own card`() =
        runTest {
            val child = fixture.child()
            val dusting = fixture.catalogTask()
            val bath = fixture.catalogTask()

            val cards = board.assign(child.id, listOf(dusting.id, bath.id), notes = listOf(CardNote(dusting.id, "Heizung")))

            assertEquals(listOf("Heizung", null), cards.map { stored(it).note })
        }

    @Test
    fun `REQ-TASK-029 next assignment starts without a note`() =
        runTest {
            val child = fixture.child()
            val task = fixture.catalogTask()
            val withNote = board.assign(child.id, listOf(task.id), notes = listOf(CardNote(task.id, "Heizung"))).single()

            val next = board.assign(child.id, listOf(task.id)).single()

            assertNull(stored(next).note)
            assertEquals("Heizung", stored(withNote).note)
        }

    @Test
    fun `REQ-TASK-029 an invalid note creates no card`() =
        runTest {
            val child = fixture.child()
            val dusting = fixture.catalogTask()
            val bath = fixture.catalogTask()

            assertFailsWith<AppException.Validation> {
                board.assign(child.id, listOf(dusting.id, bath.id), notes = listOf(CardNote(bath.id, "x".repeat(201))))
            }
            assertTrue(fixture.cardRepository.cards.isEmpty())
        }

    @Test
    fun `REQ-TASK-029 task assigned twice puts the note on both cards`() =
        runTest {
            val child = fixture.child()
            val task = fixture.catalogTask()

            val cards = board.assign(child.id, listOf(task.id, task.id), notes = listOf(CardNote(task.id, "Heizung")))

            assertEquals(listOf("Heizung", "Heizung"), cards.map { it.note })
        }

    @Test
    fun `REQ-TASK-029 parent adds, changes and clears the note`() =
        runTest {
            val child = fixture.child()
            val card = board.assign(child.id, listOf(fixture.catalogTask().id)).single()

            assertNull(card.note)
            assertEquals("Heizung", notes.setNote(card.id, " Heizung ").note)
            assertEquals("Fenster", notes.setNote(card.id, "Fenster").note)
            assertNull(notes.setNote(card.id, null).note)
            notes.setNote(card.id, "Heizung")
            assertNull(notes.setNote(card.id, "  ").note)
        }

    @Test
    fun `REQ-TASK-029 note of a reported card can still change`() =
        runTest {
            val child = fixture.child()
            val card = assignWithNote(child, "Heizung")
            board.report(child, card.id)

            assertEquals("Fenster", notes.setNote(card.id, "Fenster").note)
        }

    @Test
    fun `REQ-TASK-029 note of a done card cannot change`() =
        runTest {
            val child = fixture.child()
            val card = assignWithNote(child, "Heizung")
            board.report(child, card.id)
            board.accept(fixture.parent(), card.id)

            assertFailsWith<AppException.Conflict> { notes.setNote(card.id, "Fenster") }
            assertEquals("Heizung", stored(card).note)
        }

    @Test
    fun `REQ-TASK-029 self-assigned card takes no note`() =
        runTest {
            val child = fixture.child()
            val task = fixture.catalogTask(childSelectable = true)
            val card = fixture.pool.take(child, task.id, alreadyDone = false)

            assertFailsWith<AppException.Conflict> { notes.setNote(card.id, "Heizung") }
            assertNull(stored(card).note)
        }

    @Test
    fun `REQ-TASK-029 unknown card is not found`() =
        runTest {
            assertFailsWith<AppException.NotFound> { notes.setNote(TaskCardId("missing"), "Heizung") }
        }

    @Test
    fun `REQ-TASK-029 rejection keeps the note next to the reason`() =
        runTest {
            val child = fixture.child()
            val card = assignWithNote(child, "Heizung")
            board.report(child, card.id)

            val rejected = board.reject(fixture.parent(), card.id, "noch staubig")

            assertEquals("Heizung" to "noch staubig", rejected.note to rejected.rejectionReason)
        }
}
