package de.familyplanner.android.feature.leisure.domain

import de.familyplanner.android.feature.leisure.fakes.idea
import de.familyplanner.android.feature.leisure.fakes.noon
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IdeaRulesTest {
    private fun ids(ideas: List<Idea>) = ideas.map { it.id }

    @Test
    fun `REQ-LEIS-004 approved ideas are sorted by thumbs up, then newest`() {
        val ideas =
            listOf(
                idea("zero"),
                idea("three", voterIds = listOf("a", "b", "c")),
                idea("one-old", voterIds = listOf("a"), createdAt = noon.minusSeconds(60)),
                idea("rejected", status = IdeaStatus.REJECTED),
                idea("one-new", voterIds = listOf("a")),
                idea("pending", status = IdeaStatus.PENDING),
            )

        assertEquals(listOf("three", "one-new", "one-old", "zero", "pending", "rejected"), ids(ideas.byPopularity()))
    }

    @Test
    fun `REQ-LEIS-004 either fits indoors and outdoors, missing values are hidden`() {
        val ideas =
            listOf(
                idea("in", setting = IdeaSetting.INDOOR, cost = IdeaCost.FREE),
                idea("either", setting = IdeaSetting.EITHER, cost = IdeaCost.FREE),
                idea("out", setting = IdeaSetting.OUTDOOR, cost = IdeaCost.FREE),
                idea("pricey", setting = IdeaSetting.INDOOR, cost = IdeaCost.HIGH),
                idea("unknown"),
            )

        val indoor = ideas.filter { it.matches(IdeaFilter(setting = IdeaSetting.INDOOR, cost = IdeaCost.FREE)) }
        val outdoor = ideas.filter { it.matches(IdeaFilter(setting = IdeaSetting.OUTDOOR)) }

        assertEquals(listOf("in", "either"), ids(indoor))
        assertEquals(listOf("either", "out"), ids(outdoor))
        assertEquals(5, ideas.count { it.matches(IdeaFilter()) })
    }

    @Test
    fun `REQ-LEIS-004 duration filter matches exactly`() {
        val filter = IdeaFilter(duration = IdeaDuration.WEEKEND)

        assertTrue(idea("a", duration = IdeaDuration.WEEKEND).matches(filter))
        assertFalse(idea("b", duration = IdeaDuration.SHORT).matches(filter))
    }

    private val mixed =
        listOf(
            idea("approved", cost = IdeaCost.HIGH),
            idea("mine-pending", status = IdeaStatus.PENDING, authorId = "c-1"),
            idea("other-pending", status = IdeaStatus.PENDING, authorId = "c-2"),
            idea("mine-rejected", status = IdeaStatus.REJECTED, authorId = "c-1"),
        )

    @Test
    fun `REQ-LEIS-004 parents see all open ideas, unfiltered`() {
        val sections = ideaSections(mixed, "p-1", true, IdeaFilter(cost = IdeaCost.FREE))

        assertEquals(listOf("mine-pending", "other-pending"), ids(sections.pending))
        assertEquals(listOf("mine-rejected"), ids(sections.rejected))
        assertTrue(sections.mine.isEmpty() && sections.approved.isEmpty())
    }

    @Test
    fun `REQ-LEIS-004 children see their own suggestions`() {
        val sections = ideaSections(mixed, "c-1", false, IdeaFilter())

        assertEquals(listOf("mine-pending", "mine-rejected"), ids(sections.mine))
        assertEquals(listOf("approved"), ids(sections.approved))
        assertTrue(sections.pending.isEmpty() && sections.rejected.isEmpty())
    }

    @Test
    fun `REQ-LEIS-003 a child edits only own open ideas but deletes every own idea`() {
        val approved = idea("a", authorId = "c-1")
        val rejected = idea("r", authorId = "c-1", status = IdeaStatus.REJECTED)

        assertFalse(approved.canEdit("c-1", false))
        assertTrue(rejected.canEdit("c-1", false))
        assertTrue(approved.canDelete("c-1", false))
        assertFalse(rejected.canEdit("c-2", false))
        assertFalse(approved.canDelete("c-2", false))
        assertTrue(approved.canEdit("p-1", true) && approved.canDelete("p-1", true))
    }

    @Test
    fun `REQ-LEIS-002 only parents review pending ideas`() {
        val pending = idea("p", status = IdeaStatus.PENDING)

        assertTrue(pending.canReview(true))
        assertFalse(pending.canReview(false))
        assertFalse(idea("a").canReview(true))
    }

    @Test
    fun `REQ-LEIS-005 only approved ideas can be voted on`() {
        assertTrue(idea("a").canVote())
        assertFalse(idea("p", status = IdeaStatus.PENDING).canVote())
        assertTrue(idea("a", voterIds = listOf("c-1")).hasVoted("c-1"))
    }

    @Test
    fun `REQ-LEIS-006 badge counts pending ideas`() {
        val statuses = mapOf("a" to IdeaStatus.PENDING, "b" to IdeaStatus.APPROVED, "c" to IdeaStatus.PENDING)

        assertEquals(2, pendingCount(statuses))
    }
}
