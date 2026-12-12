package de.familyplanner.android.feature.leisure.domain

import de.familyplanner.android.feature.leisure.domain.notice.IdeaNotice
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import de.familyplanner.android.feature.leisure.domain.notice.ideaNotices
import de.familyplanner.android.feature.leisure.fakes.idea
import de.familyplanner.android.feature.leisure.fakes.memberNames
import de.familyplanner.android.feature.leisure.fakes.noon
import org.junit.Test
import kotlin.test.assertEquals

class IdeaNoticeRulesTest {
    private fun snapshot(vararg statuses: Pair<String, IdeaStatus>) = IdeaSnapshot(statuses.toMap(), noon.minusSeconds(60))

    private val pending = idea("i-1", status = IdeaStatus.PENDING, authorId = "c-1")

    @Test
    fun `REQ-LEIS-006 the first sync only sets the baseline`() {
        assertEquals(emptyList(), ideaNotices(true, "p-1", null, listOf(pending), memberNames))
    }

    @Test
    fun `REQ-LEIS-006 parents hear about new and resubmitted ideas once`() {
        val expected = listOf(IdeaNotice.Proposed("i-1", "Ben", "Kletterhalle", "🧗"))

        assertEquals(expected, ideaNotices(true, "p-1", snapshot(), listOf(pending), memberNames))
        assertEquals(expected, ideaNotices(true, "p-1", snapshot("i-1" to IdeaStatus.REJECTED), listOf(pending), memberNames))
        assertEquals(emptyList(), ideaNotices(true, "p-1", snapshot("i-1" to IdeaStatus.PENDING), listOf(pending), memberNames))
    }

    @Test
    fun `REQ-LEIS-006 a child hears about its own decisions with the reason`() {
        val before = snapshot("i-1" to IdeaStatus.PENDING, "i-2" to IdeaStatus.PENDING, "i-3" to IdeaStatus.PENDING)
        val current =
            listOf(
                idea("i-1"),
                idea("i-2", status = IdeaStatus.REJECTED, reason = "Zu teuer"),
                idea("i-3", authorId = "c-2"),
            )

        assertEquals(
            listOf(
                IdeaNotice.Approved("i-1", "Kletterhalle", "🧗"),
                IdeaNotice.Rejected("i-2", "Kletterhalle", "🧗", "Zu teuer"),
            ),
            ideaNotices(false, "c-1", before, current, emptyMap()),
        )
    }

    @Test
    fun `REQ-LEIS-006 a decision between two syncs is reported even without an earlier entry`() {
        val decidedNow = idea("new", decidedAt = noon)
        val decidedBefore = idea("old", decidedAt = noon.minusSeconds(120))

        val notices = ideaNotices(false, "c-1", snapshot(), listOf(decidedNow, decidedBefore), emptyMap())

        assertEquals(listOf("new"), notices.map { it.ideaId })
    }
}
