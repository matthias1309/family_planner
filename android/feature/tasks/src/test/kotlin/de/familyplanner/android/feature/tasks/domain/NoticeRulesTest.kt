package de.familyplanner.android.feature.tasks.domain

import de.familyplanner.android.feature.tasks.domain.board.TaskCard
import de.familyplanner.android.feature.tasks.domain.board.TaskStatus
import de.familyplanner.android.feature.tasks.domain.notice.TaskNotice
import de.familyplanner.android.feature.tasks.domain.notice.taskNotices
import de.familyplanner.android.feature.tasks.fakes.card
import de.familyplanner.android.feature.tasks.fakes.lane
import kotlin.test.Test
import kotlin.test.assertEquals

class NoticeRulesTest {
    private fun ben(vararg cards: de.familyplanner.android.feature.tasks.domain.board.TaskCard) = lane("c-1", "Ben", *cards)

    @Test
    fun `REQ-TASK-030 first sync only records a baseline`() {
        val now = listOf(ben(card("a", status = TaskStatus.REVIEW)))

        assertEquals(emptyList(), taskNotices(isParent = true, memberId = "p-1", previous = null, current = now))
        assertEquals(emptyList(), taskNotices(isParent = false, memberId = "c-1", previous = null, current = now))
    }

    @Test
    fun `REQ-TASK-030 parents hear about newly reported cards once`() {
        val before = listOf(ben(card("a")))
        val after = listOf(ben(card("a", title = "Bad putzen", status = TaskStatus.REVIEW)))

        assertEquals(listOf(TaskNotice.Reported("a", "Bad putzen", "Ben")), taskNotices(true, "p-1", before, after))
        assertEquals(emptyList(), taskNotices(true, "p-1", after, after))
    }

    @Test
    fun `REQ-TASK-030 parents hear about a card that is new and already reported`() {
        val after = listOf(ben(card("a", status = TaskStatus.REVIEW)))

        assertEquals(1, taskNotices(true, "p-1", emptyList(), after).size)
    }

    @Test
    fun `REQ-TASK-030 child hears about new, accepted and rejected own cards`() {
        val before =
            listOf(ben(card("r", status = TaskStatus.REVIEW), card("t", status = TaskStatus.TODO), card("x", status = TaskStatus.REVIEW)))
        val after =
            listOf(
                ben(
                    card("n", title = "Neu"),
                    card("r", title = "Bad", status = TaskStatus.DONE, points = 3),
                    card("t", status = TaskStatus.DONE, points = 1),
                    card("x", title = "Zimmer", status = TaskStatus.TODO, reason = "Unter dem Bett"),
                ),
            )

        val notices = taskNotices(false, "c-1", before, after)

        assertEquals(
            setOf(
                TaskNotice.Assigned("n", "Neu"),
                TaskNotice.Accepted("r", "Bad", 3),
                TaskNotice.Accepted("t", "Aufgabe t", 1),
                TaskNotice.Rejected("x", "Zimmer", "Unter dem Bett"),
            ),
            notices.toSet(),
        )
    }

    @Test
    fun `REQ-TASK-030 child hears nothing about siblings or own reports`() {
        val before = listOf(ben(card("a")), lane("c-2", "Lea", card("l", "c-2")))
        val after =
            listOf(
                ben(card("a", status = TaskStatus.REVIEW)),
                lane("c-2", "Lea", card("l", "c-2", status = TaskStatus.DONE), card("m", "c-2")),
            )

        assertEquals(emptyList(), taskNotices(false, "c-1", before, after))
    }

    @Test
    fun `REQ-TASK-030 removed cards are not announced`() {
        val before = listOf(ben(card("a", status = TaskStatus.REVIEW)))

        assertEquals(emptyList(), taskNotices(true, "p-1", before, listOf(ben())))
        assertEquals(emptyList(), taskNotices(false, "c-1", before, listOf(ben())))
    }

    @Test
    fun `REQ-TASK-028 a self-assigned new todo gives the child no notice`() {
        val after = listOf(ben(card("a", selfAssigned = true)))

        assertEquals(emptyList(), taskNotices(false, "c-1", emptyList(), after))
    }

    private fun childNotices(
        before: TaskCard?,
        after: TaskCard,
    ) = taskNotices(false, "c-1", listOf(ben(*listOfNotNull(before).toTypedArray())), listOf(ben(after)))

    @Test
    fun `REQ-TASK-032 a new card carries its note`() {
        assertEquals(
            listOf<TaskNotice>(TaskNotice.Assigned("a", "Bad", "Heizung")),
            childNotices(null, card("a", title = "Bad", note = "Heizung")),
        )
    }

    @Test
    fun `REQ-TASK-032 the child hears about an added or changed note`() {
        val added = childNotices(card("a"), card("a", title = "Bad", note = "a"))
        val changed = childNotices(card("a", note = "a"), card("a", title = "Bad", note = "b"))

        assertEquals(listOf<TaskNotice>(TaskNotice.NoteChanged("a", "Bad", "a")), added)
        assertEquals(listOf<TaskNotice>(TaskNotice.NoteChanged("a", "Bad", "b")), changed)
    }

    @Test
    fun `REQ-TASK-032 no notice for a removed or unchanged note or outside todo`() {
        val review = TaskStatus.REVIEW

        assertEquals(emptyList(), childNotices(card("a", note = "a"), card("a")))
        assertEquals(emptyList(), childNotices(card("a", note = "a"), card("a", note = "a")))
        assertEquals(emptyList(), childNotices(card("a", status = review), card("a", status = review, note = "b")))
        assertEquals(emptyList(), childNotices(card("a"), card("a", status = review, note = "b")))
    }

    @Test
    fun `REQ-TASK-032 no note notice for parents or sibling cards`() {
        val before = listOf(ben(card("a")), lane("c-2", "Lea", card("l", "c-2")))
        val after = listOf(ben(card("a", note = "x")), lane("c-2", "Lea", card("l", "c-2", note = "y")))

        assertEquals(emptyList(), taskNotices(true, "p-1", before, after))
        assertEquals(listOf("a"), taskNotices(false, "c-1", before, after).map { it.cardId })
    }

    @Test
    fun `REQ-TASK-032 rejection and changed note arrive as one notice`() {
        val before = card("a", status = TaskStatus.REVIEW, note = "alt")

        assertEquals(
            listOf<TaskNotice>(TaskNotice.Rejected("a", "Bad", "Ecken", "neu")),
            childNotices(before, card("a", title = "Bad", reason = "Ecken", note = "neu")),
        )
        assertEquals(
            listOf<TaskNotice>(TaskNotice.Rejected("a", "Bad", "Ecken", null)),
            childNotices(before, card("a", title = "Bad", reason = "Ecken", note = "alt")),
        )
    }
}
