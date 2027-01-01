package de.familyplanner.leisure.idea

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.Actor
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val NOW: Instant = Instant.parse("2026-12-14T10:00:00Z")

class IdeaTest {
    private fun idea(
        id: String,
        status: IdeaStatus = IdeaStatus.APPROVED,
        votes: Int = 0,
        createdAt: Instant = NOW,
    ) = Idea(
        id = IdeaId(id),
        title = id,
        emoji = "🎈",
        note = null,
        link = null,
        setting = null,
        cost = null,
        duration = null,
        status = status,
        rejectionReason = null,
        authorId = MemberId("author"),
        voterIds = (1..votes).map { MemberId("voter-$it") },
        createdAt = createdAt,
        updatedAt = createdAt,
        decidedAt = null,
    )

    @Test
    fun `REQ-LEIS-001 title and emoji are trimmed and blank optional texts become null`() {
        val clean = validated(IdeaInput("  Zoo ", " 🦒 ", note = "  ", link = ""))

        assertEquals("Zoo", clean.title)
        assertEquals("🦒", clean.emoji)
        assertNull(clean.note)
        assertNull(clean.link)
    }

    @Test
    fun `REQ-LEIS-001 missing emoji, too long title or note are rejected`() {
        val invalid =
            listOf(
                IdeaInput(" ", "🎈"),
                IdeaInput("Zoo", "  "),
                IdeaInput("a".repeat(IDEA_TITLE_MAX + 1), "🎈"),
                IdeaInput("Zoo", "e".repeat(IDEA_EMOJI_MAX + 1)),
                IdeaInput("Zoo", "🎈", note = "n".repeat(IDEA_NOTE_MAX + 1)),
            )

        invalid.forEach { assertFailsWith<AppException.Validation> { validated(it) } }
    }

    @Test
    fun `REQ-LEIS-001 link must be http or https`() {
        assertEquals("https://zoo.example", validated(IdeaInput("Zoo", "🦒", link = " https://zoo.example ")).link)
        assertFailsWith<AppException.Validation> { validated(IdeaInput("Zoo", "🦒", link = "ftp://zoo.example")) }
        assertFailsWith<AppException.Validation> { validated(IdeaInput("Zoo", "🦒", link = "https://")) }
    }

    @Test
    fun `REQ-LEIS-002 pending and rejected ideas are visible to author and parents only`() {
        val author = Actor(MemberId("author"), Role.CHILD)
        val sibling = Actor(MemberId("sibling"), Role.CHILD)
        val parent = Actor(MemberId("parent"), Role.PARENT)

        listOf(IdeaStatus.PENDING, IdeaStatus.REJECTED).forEach {
            assertTrue(idea("a", it).isVisibleTo(author))
            assertTrue(idea("a", it).isVisibleTo(parent))
            assertFalse(idea("a", it).isVisibleTo(sibling))
        }
        assertTrue(idea("a").isVisibleTo(sibling))
    }

    @Test
    fun `REQ-LEIS-004 approved ideas sort by votes then newest, pending and rejected after`() {
        val later = NOW.plusSeconds(60)
        val ideas =
            listOf(
                idea("rejected", IdeaStatus.REJECTED, createdAt = later),
                idea("pending", IdeaStatus.PENDING, createdAt = later),
                idea("none-b"),
                idea("none-a"),
                idea("none-new", createdAt = later),
                idea("one", votes = 1),
                idea("three", votes = 3),
            )

        val sorted = ideas.byPopularity().map { it.id.value }

        assertEquals(listOf("three", "one", "none-new", "none-a", "none-b", "pending", "rejected"), sorted)
    }
}
