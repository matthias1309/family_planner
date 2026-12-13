package de.familyplanner.android.core.ui.schedule

import de.familyplanner.android.core.data.AppError
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleTest {
    private val saturday = LocalDate.of(2026, 12, 19)
    private val draft = ScheduleDraft(startDate = saturday, participantIds = listOf("p-1"))

    private fun message(draft: ScheduleDraft) = validateSchedule(draft)?.message

    @Test
    fun `REQ-LEIS-010 end date before start date is rejected`() {
        val invalid = draft.copy(hasEndDate = true, endDate = saturday.minusDays(1))

        assertEquals(AppError.Validation("Das Enddatum liegt vor dem Startdatum"), validateSchedule(invalid))
    }

    @Test
    fun `REQ-LEIS-010 end time needs a start time`() {
        assertEquals("Eine Endzeit braucht eine Startzeit", message(draft.copy(hasEndTime = true)))
    }

    @Test
    fun `REQ-LEIS-010 end time must follow the start time on a single day only`() {
        val timed = draft.copy(hasStartTime = true, hasEndTime = true, startTime = LocalTime.of(14, 0), endTime = LocalTime.of(14, 0))

        assertEquals("Die Endzeit liegt nicht nach der Startzeit", message(timed))
        assertNull(validateSchedule(timed.copy(hasEndDate = true, endDate = saturday.plusDays(1))))
    }

    @Test
    fun `REQ-LEIS-010 between one and twenty participants`() {
        assertEquals("Mindestens eine Person muss teilnehmen", message(draft.copy(participantIds = emptyList())))
        assertEquals("Höchstens 20 Personen können teilnehmen", message(draft.copy(participantIds = (1..21).map { "m-$it" })))
        assertNull(validateSchedule(draft))
    }

    @Test
    fun `an end date equal to the start date and unused times are dropped`() {
        val schedule = draft.copy(hasEndDate = true, endTime = LocalTime.of(18, 0)).toSchedule()

        assertEquals(Schedule(saturday, null, null, null), schedule)
        assertTrue(schedule.isAllDay)
    }

    @Test
    fun `a schedule survives the round trip through the form`() {
        val schedule = Schedule(saturday, LocalTime.of(10, 0), saturday.plusDays(1), LocalTime.of(9, 0))

        val restored = ScheduleDraft.of(schedule, listOf("p-1"))

        assertEquals(schedule, restored.toSchedule())
        assertEquals(listOf("p-1"), restored.participantIds)
    }

    @Test
    fun `moving the start keeps the length`() {
        val weekend = draft.copy(hasEndDate = true, endDate = saturday.plusDays(1))

        assertEquals(saturday.plusDays(8), weekend.withStartDate(saturday.plusDays(7)).endDate)
    }

    @Test
    fun `next saturday is today on a saturday`() {
        assertEquals(LocalDate.of(2026, 12, 12), nextSaturday(LocalDate.of(2026, 12, 12)))
        assertEquals(saturday, nextSaturday(LocalDate.of(2026, 12, 16)))
        assertEquals(saturday, nextSaturday(LocalDate.of(2026, 12, 13)))
    }

    @Test
    fun `touches and upcoming include the last day across the turn of the year`() {
        val schedule = Schedule(LocalDate.of(2026, 12, 31), null, LocalDate.of(2027, 1, 1), null)

        assertTrue(schedule.touches(LocalDate.of(2027, 1, 1)))
        assertFalse(schedule.touches(LocalDate.of(2027, 1, 2)))
        assertTrue(schedule.isUpcoming(LocalDate.of(2027, 1, 1)))
        assertFalse(schedule.isUpcoming(LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun `all day comes before timed entries of the same day`() {
        val timed = Schedule(saturday, LocalTime.of(8, 0), null, null)
        val allDay = Schedule(saturday, null, null, null)
        val earlier = Schedule(saturday.minusDays(1), LocalTime.of(20, 0), null, null)

        assertEquals(listOf(earlier, allDay, timed), listOf(timed, allDay, earlier).sortedWith(ScheduleOrder))
    }
}
