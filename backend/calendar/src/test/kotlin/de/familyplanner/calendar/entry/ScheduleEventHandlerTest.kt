package de.familyplanner.calendar.entry

import de.familyplanner.calendar.fakes.CalendarFixture
import de.familyplanner.core.events.ScheduledEntryWithdrawn
import de.familyplanner.core.events.TaskAccepted
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScheduleEventHandlerTest {
    private val fixture = CalendarFixture()
    private val entries get() =
        fixture.repository.entries.values
            .toList()

    @Test
    fun `REQ-CAL-003 published event creates an entry with its origin`() =
        runTest {
            val parent = fixture.parent()

            fixture.deliver(fixture.published(listOf(parent.id.value)))

            val entry = entries.single()
            assertEquals(EntryOrigin("leisure", "a1", "leisure.idea", "idea-1"), entry.origin)
            assertEquals("Zoo" to "🦒", entry.title to entry.emoji)
            assertEquals(listOf(parent.id), entry.participantIds)
            assertEquals(1_000L, entry.updatedAt.toEpochMilli())
        }

    @Test
    fun `REQ-CAL-003 the same event twice creates one entry`() =
        runTest {
            val event = fixture.published(listOf(fixture.parent().id.value))

            fixture.deliver(event)
            fixture.deliver(event)

            assertEquals(1, entries.size)
        }

    @Test
    fun `REQ-CAL-003 a later published event updates the entry`() =
        runTest {
            val who = listOf(fixture.parent().id.value)
            fixture.deliver(fixture.published(who))
            val first = entries.single()

            fixture.deliver(fixture.published(who, title = "Tierpark", date = "2026-12-20"))

            val updated = entries.single()
            assertEquals(first.id, updated.id)
            assertEquals("Tierpark" to "2026-12-20", updated.title to updated.schedule.startDate.toString())
        }

    @Test
    fun `REQ-CAL-003 withdrawn removes the entry and unknown ones are ignored`() =
        runTest {
            fixture.deliver(fixture.published(listOf(fixture.parent().id.value)))

            fixture.deliver(ScheduledEntryWithdrawn("leisure", "other", 2_000L))
            assertEquals(1, entries.size)

            fixture.deliver(ScheduledEntryWithdrawn("leisure", "a1", 2_000L))
            fixture.deliver(ScheduledEntryWithdrawn("leisure", "a1", 2_000L))
            assertTrue(entries.isEmpty())
        }

    @Test
    fun `REQ-CAL-003 an unknown participant is skipped`() =
        runTest {
            val parent = fixture.parent()

            fixture.deliver(fixture.published(listOf("removed-member", parent.id.value)))

            assertEquals(listOf(parent.id), entries.single().participantIds)
        }

    @Test
    fun `REQ-CAL-003 duplicate participants and over-long texts cannot block the subscriber`() =
        runTest {
            val parent = fixture.parent()
            val event = fixture.published(listOf(parent.id.value, parent.id.value), title = "x".repeat(60))

            fixture.deliver(event.copy(note = "n".repeat(600)))

            val entry = entries.single()
            assertEquals(listOf(parent.id), entry.participantIds)
            assertEquals(ENTRY_TITLE_MAX, entry.title.length)
            assertEquals(ENTRY_NOTE_MAX, entry.note?.length)
        }

    @Test
    fun `events of other kinds are ignored`() =
        runTest {
            fixture.deliver(TaskAccepted("c1", "m1", "Bad putzen", 2, "p1", 1L))
            fixture.deliver(null)

            assertTrue(entries.isEmpty())
        }
}
