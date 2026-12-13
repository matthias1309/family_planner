package de.familyplanner.android.feature.leisure.domain.activity

import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.nextWeek
import de.familyplanner.android.feature.leisure.fakes.today
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals

class ActivityRulesTest {
    private val cancelled = activity("c", day = today, status = ActivityStatus.CANCELLED)
    private val timed = activity("t", time = LocalTime.of(14, 0))
    private val allDay = activity("a")
    private val later = activity("l", day = nextWeek.plusDays(1))
    private val other = activity("o", ideaId = "i-2")

    @Test
    fun `REQ-LEIS-004 the next date of an idea ignores cancelled ones`() {
        val next = nextActivities(listOf(later, cancelled, timed, allDay, other))

        assertEquals(mapOf("i-1" to allDay, "i-2" to other), next)
        assertEquals(listOf(allDay, timed, later), plannedFor(listOf(later, cancelled, timed, allDay, other), "i-1"))
    }

    @Test
    fun `REQ-LEIS-010 the form is prefilled with the next saturday, all day, everyone`() {
        val wednesday = LocalDate.of(2026, 12, 16)

        val draft = initialDraft(null, wednesday, listOf("p-1", "c-1"))

        assertEquals(ScheduleDraft(LocalDate.of(2026, 12, 19), participantIds = listOf("p-1", "c-1")), draft)
    }

    @Test
    fun `REQ-LEIS-010 a weekend idea lasts until sunday`() {
        val draft = initialDraft(IdeaDuration.WEEKEND, today, listOf("p-1"))

        assertEquals(today, draft.startDate)
        assertEquals(today.plusDays(1), draft.toSchedule().endDate)
    }

    @Test
    fun `REQ-LEIS-020 a completed activity is not the next date of its idea`() {
        val done = activity("d", day = today, diaryEntryId = "e")

        assertEquals(mapOf("i-1" to later), nextActivities(listOf(done, later)))
        assertEquals(listOf(done, later), plannedFor(listOf(later, done), "i-1"))
    }
}
