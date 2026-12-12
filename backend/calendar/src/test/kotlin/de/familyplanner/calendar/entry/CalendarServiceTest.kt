package de.familyplanner.calendar.entry

import de.familyplanner.calendar.fakes.CalendarFixture
import de.familyplanner.core.error.AppException
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalendarServiceTest {
    private val fixture = CalendarFixture()
    private val calendar = fixture.calendar

    @Test
    fun `REQ-CAL-002 parent adds free entry Oma kommt on friday all day`() =
        runTest {
            val parent = fixture.parent()

            val created = calendar.create(parent, fixture.input(parent))

            assertEquals("Oma kommt", created.title)
            assertNull(created.schedule.startTime)
            assertNull(created.origin)
            assertEquals(listOf(parent.id), created.participantIds)
            assertEquals(created, calendar.get(created.id))
        }

    @Test
    fun `REQ-CAL-002 child cannot add, change or delete entries`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val created = calendar.create(parent, fixture.input(parent))

            assertFailsWith<AppException.Forbidden> { calendar.create(child, fixture.input(child)) }
            assertFailsWith<AppException.Forbidden> { calendar.update(child, created.id, fixture.input(child)) }
            assertFailsWith<AppException.Forbidden> { calendar.delete(child, created.id) }
        }

    @Test
    fun `REQ-CAL-002 parent edits and deletes a free entry`() =
        runTest {
            val parent = fixture.parent()
            val created = calendar.create(parent, fixture.input(parent))

            val updated = calendar.update(parent, created.id, fixture.input(parent, title = "Opa kommt", date = "2026-12-19"))
            assertEquals("Opa kommt", updated.title)
            assertEquals(LocalDate.parse("2026-12-19"), updated.schedule.startDate)

            calendar.delete(parent, created.id)
            assertFailsWith<AppException.NotFound> { calendar.get(created.id) }
            assertFailsWith<AppException.NotFound> { calendar.delete(parent, created.id) }
            assertFailsWith<AppException.NotFound> { calendar.update(parent, created.id, fixture.input(parent)) }
        }

    @Test
    fun `REQ-CAL-002 an entry from another module cannot be changed here`() =
        runTest {
            val parent = fixture.parent()
            fixture.deliver(fixture.published(listOf(parent.id.value)))
            val copy =
                fixture.repository.entries.values
                    .single()

            assertFailsWith<AppException.Conflict> { calendar.update(parent, copy.id, fixture.input(parent)) }
            assertFailsWith<AppException.Conflict> { calendar.delete(parent, copy.id) }
            assertEquals("Zoo", calendar.get(copy.id).title)
        }

    @Test
    fun `REQ-CAL-001 list returns the entries touching the range sorted by start`() =
        runTest {
            val parent = fixture.parent()
            calendar.create(parent, fixture.input(parent, "Später", "2026-12-21"))
            calendar.create(parent, fixture.input(parent, "Ferien", "2026-12-10", end = "2026-12-14"))
            calendar.create(parent, fixture.input(parent, "Turnier", "2026-12-20", time = "09:00"))
            calendar.create(parent, fixture.input(parent, "Vorbei", "2026-12-13"))

            val listed = calendar.list("2026-12-14", "2026-12-20")

            assertEquals(listOf("Ferien", "Turnier"), listed.map { it.title })
        }

    @Test
    fun `REQ-CAL-001 an invalid range is rejected`() =
        runTest {
            assertFailsWith<AppException.Validation> { calendar.list("2026-12-14", "2026-12-13") }
            assertFailsWith<AppException.Validation> { calendar.list("gestern", "2026-12-13") }
            assertTrue(calendar.list("2026-12-14", "2026-12-14").isEmpty())
        }
}
