package de.familyplanner.core.events

import de.familyplanner.core.time.Schedule
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DomainEventCodecTest {
    private val accepted = TaskAccepted("c1", "m1", "Bad putzen", 3, "p1", 1_000L)

    @Test
    fun `DomainEventCodec round-trips TaskAccepted`() {
        val (type, payload) = DomainEventCodec.encode(accepted)

        assertEquals("task.accepted.v1", type)
        assertEquals(accepted, DomainEventCodec.decode(type, payload))
    }

    @Test
    fun `DomainEventCodec round-trips CookingConfirmed`() {
        val confirmed = CookingConfirmed("d1", "m1", "Spaghetti", "2026-10-14", "p1", 2_000L)

        val (type, payload) = DomainEventCodec.encode(confirmed)

        assertEquals("cooking.confirmed.v1", type)
        assertEquals(confirmed, DomainEventCodec.decode(type, payload))
    }

    @Test
    fun `REQ-CAL-003 DomainEventCodec round-trips ScheduledEntryPublished with and without optional fields`() {
        val bare =
            ScheduledEntryPublished(
                source = "leisure",
                sourceId = "a1",
                targetType = "leisure.idea",
                targetId = "i1",
                title = "Zoo",
                emoji = "🦁",
                startDate = "2026-12-19",
                participantIds = listOf("m1", "m2"),
                publishedAt = 3_000L,
            )
        val full = bare.copy(note = "Proviant", startTime = "14:00", endDate = "2026-12-20", endTime = "18:00")

        listOf(bare, full).forEach { event ->
            val (type, payload) = DomainEventCodec.encode(event)

            assertEquals("schedule.entry.published.v1", type)
            assertEquals(event, DomainEventCodec.decode(type, payload))
        }
        assertEquals(
            Schedule(LocalDate.parse("2026-12-19"), LocalTime.of(14, 0), LocalDate.parse("2026-12-20"), LocalTime.of(18, 0)),
            full.schedule(),
        )
        assertEquals(Schedule(LocalDate.parse("2026-12-19"), null, null, null), bare.schedule())
    }

    @Test
    fun `REQ-CAL-003 DomainEventCodec round-trips ScheduledEntryWithdrawn`() {
        val withdrawn = ScheduledEntryWithdrawn("leisure", "a1", 4_000L)

        val (type, payload) = DomainEventCodec.encode(withdrawn)

        assertEquals("schedule.entry.withdrawn.v1", type)
        assertEquals(withdrawn, DomainEventCodec.decode(type, payload))
    }

    @Test
    fun `DomainEventCodec decodes an unknown type to null`() {
        assertNull(DomainEventCodec.decode("future.thing.v9", "{}"))
    }

    @Test
    fun `DomainEventCodec ignores unknown payload fields`() {
        val payload = """{"cardId":"c","memberId":"m","title":"t","points":1,"acceptedBy":"p","acceptedAt":1,"extra":true}"""

        assertEquals(TaskAccepted("c", "m", "t", 1, "p", 1L), DomainEventCodec.decode("task.accepted.v1", payload))
    }
}
