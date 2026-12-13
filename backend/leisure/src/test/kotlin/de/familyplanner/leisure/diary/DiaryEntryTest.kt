package de.familyplanner.leisure.diary

import de.familyplanner.core.error.AppException
import de.familyplanner.core.time.schedule
import de.familyplanner.leisure.activity.Activity
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.activity.ActivityStatus
import de.familyplanner.leisure.idea.IdeaId
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

private val TODAY: LocalDate = LocalDate.parse("2026-12-14")
private val NOW: Instant = Instant.parse("2026-12-14T10:00:00Z")

class DiaryEntryTest {
    private fun activity(
        start: String,
        end: String? = null,
        status: ActivityStatus = ActivityStatus.PLANNED,
        entry: DiaryEntryId? = null,
    ) = Activity(
        ActivityId("a"),
        IdeaId("i"),
        "Zoo",
        "🦒",
        schedule(start, null, end, null),
        emptyList(),
        status,
        NOW,
        NOW,
        null,
        entry,
    )

    private fun entry(
        id: String,
        start: String,
        completedAt: Instant = NOW,
    ) = DiaryEntry(
        DiaryEntryId(id),
        null,
        null,
        "Zoo",
        "🦒",
        schedule(start, null, null, null),
        emptyList(),
        emptyList(),
        null,
        completedAt,
    )

    @Test
    fun `REQ-LEIS-020 an activity can be completed from its first day on`() {
        assertNull(activity("2026-12-14").completionBlocker(TODAY))
        assertNull(activity("2026-12-13").completionBlocker(TODAY))
        assertNull(activity("2026-12-14", "2026-12-15").completionBlocker(TODAY))
        assertEquals(CompletionOutcome.NotYetHappened, activity("2026-12-15").completionBlocker(TODAY))
    }

    @Test
    fun `REQ-LEIS-020 cancelled or completed activities cannot be completed`() {
        val cancelled = activity("2026-12-20", status = ActivityStatus.CANCELLED)

        assertEquals(CompletionOutcome.Cancelled, cancelled.completionBlocker(TODAY))
        assertEquals(
            CompletionOutcome.AlreadyCompleted,
            activity("2026-12-13", entry = DiaryEntryId("e")).completionBlocker(TODAY),
        )
    }

    @Test
    fun `REQ-LEIS-023 entries are ordered newest first`() {
        val entries =
            listOf(
                entry("old", "2026-12-01"),
                entry("early", "2026-12-12", NOW.minusSeconds(60)),
                entry("late", "2026-12-12"),
            )

        assertEquals(listOf("late", "early", "old"), entries.newestFirst().map { it.id.value })
    }

    @Test
    fun `REQ-LEIS-021 the comment is trimmed, blank means none and 200 characters are the limit`() {
        assertEquals("Schön", normalizedComment("  Schön "))
        assertNull(normalizedComment("   "))
        assertNull(normalizedComment(null))
        assertEquals(COMMENT_MAX, normalizedComment("a".repeat(COMMENT_MAX))?.length)
        assertFailsWith<AppException.Validation> { normalizedComment("a".repeat(COMMENT_MAX + 1)) }
    }
}
