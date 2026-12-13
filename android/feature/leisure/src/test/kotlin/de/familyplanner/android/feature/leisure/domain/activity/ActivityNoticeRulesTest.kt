package de.familyplanner.android.feature.leisure.domain.activity

import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivityNoticeKind
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivitySnapshot
import de.familyplanner.android.feature.leisure.domain.activity.notice.KnownActivity
import de.familyplanner.android.feature.leisure.domain.activity.notice.activityNotices
import de.familyplanner.android.feature.leisure.domain.activity.notice.vanishedActivities
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.nextWeek
import de.familyplanner.android.feature.leisure.fakes.today
import org.junit.Test
import kotlin.test.assertEquals

class ActivityNoticeRulesTest {
    private val planned = activity("x")

    private fun known(
        activity: Activity = planned,
        isParticipant: Boolean = true,
    ) = ActivitySnapshot(
        mapOf(activity.id to KnownActivity(activity.ideaTitle, activity.ideaEmoji, activity.schedule, isParticipant)),
    )

    private fun kinds(
        previous: ActivitySnapshot?,
        vararg current: Activity,
    ) = activityNotices("c-1", previous, current.toList(), today).map { it.kind }

    private val empty = ActivitySnapshot(emptyMap())

    @Test
    fun `REQ-LEIS-011 the first run reports nothing`() {
        assertEquals(emptyList(), kinds(null, planned))
    }

    @Test
    fun `REQ-LEIS-011 a participant is told about a new date`() {
        assertEquals(listOf(ActivityNoticeKind.PLANNED), kinds(empty, planned))
        assertEquals(listOf(ActivityNoticeKind.PLANNED), kinds(known(isParticipant = false), planned))
    }

    @Test
    fun `REQ-LEIS-011 moved, cancelled and removed dates are reported`() {
        val moved = planned.copy(schedule = planned.schedule.copy(startDate = nextWeek.plusDays(1)))

        assertEquals(listOf(ActivityNoticeKind.RESCHEDULED), kinds(known(), moved))
        assertEquals(listOf(ActivityNoticeKind.CANCELLED), kinds(known(), planned.copy(status = ActivityStatus.CANCELLED)))
        assertEquals(listOf(ActivityNoticeKind.REMOVED), kinds(known(), planned.copy(participantIds = listOf("p-1"))))
    }

    @Test
    fun `REQ-LEIS-011 a vanished upcoming date counts as cancelled, a past one does not`() {
        assertEquals(listOf(ActivityNoticeKind.CANCELLED), kinds(known()))
        assertEquals(emptyList(), kinds(known(activity("x", day = today.minusDays(1)))))
    }

    @Test
    fun `REQ-LEIS-011 nothing for others, unchanged or past dates`() {
        val withoutMe = planned.copy(participantIds = listOf("p-1"))

        assertEquals(emptyList(), kinds(known(), planned))
        assertEquals(emptyList(), kinds(empty, withoutMe))
        assertEquals(emptyList(), kinds(known(isParticipant = false), planned.copy(status = ActivityStatus.CANCELLED)))
        assertEquals(emptyList(), kinds(known(isParticipant = false)))
        assertEquals(emptyList(), kinds(empty, activity("past", day = today.minusDays(1))))
    }

    @Test
    fun `REQ-LEIS-020 a vanished completed date is not reported as cancelled`() {
        val completed = known().activities.mapValues { it.value.copy(isCompleted = true) }

        assertEquals(emptyList(), kinds(ActivitySnapshot(completed)))
    }

    @Test
    fun `REQ-LEIS-020 a completed date never causes a notice`() {
        val completed = activity("x", day = today, diaryEntryId = "d")

        assertEquals(emptyList(), kinds(empty, completed))
        assertEquals(emptyList(), kinds(known(), completed.copy(participantIds = listOf("p-1"))))
    }

    @Test
    fun `REQ-LEIS-020 dates with a diary entry elsewhere are no cancellations`() {
        assertEquals(setOf("x"), vanishedActivities(known(), emptyList(), today).keys)
        assertEquals(emptyList(), activityNotices("c-1", known(), emptyList(), today, completedElsewhere = setOf("x")))
    }
}
