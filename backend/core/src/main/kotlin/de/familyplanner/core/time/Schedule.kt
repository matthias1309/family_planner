package de.familyplanner.core.time

import de.familyplanner.core.error.AppException
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

val FAMILY_ZONE: ZoneId = ZoneId.of("Europe/Berlin")

fun today(clock: Clock): LocalDate = LocalDate.now(clock.withZone(FAMILY_ZONE))

/** Local calendar dates in [FAMILY_ZONE]; without [startTime] the entry lasts all day (ADR-0022). */
data class Schedule(
    val startDate: LocalDate,
    val startTime: LocalTime?,
    val endDate: LocalDate?,
    val endTime: LocalTime?,
) {
    val lastDate: LocalDate get() = endDate ?: startDate

    fun touches(
        from: LocalDate,
        to: LocalDate,
    ): Boolean = !startDate.isAfter(to) && !lastDate.isBefore(from)

    fun isUpcoming(today: LocalDate): Boolean = !lastDate.isBefore(today)
}

/** By start; all-day entries come before timed entries of the same day. */
val SCHEDULE_ORDER: Comparator<Schedule> =
    compareBy<Schedule> { it.startDate }.thenBy(nullsFirst<LocalTime>()) { it.startTime }

/** Parses and checks the raw API values; an end date equal to the start date is stored as `null`. */
fun schedule(
    startDate: String,
    startTime: String?,
    endDate: String?,
    endTime: String?,
): Schedule {
    val start = parseDate(startDate, "startDate")
    val from = startTime?.takeIf { it.isNotEmpty() }?.let { parseTime(it, "startTime") }
    val last = endDate?.takeIf { it.isNotEmpty() }?.let { parseDate(it, "endDate") }
    val to = endTime?.takeIf { it.isNotEmpty() }?.let { parseTime(it, "endTime") }
    if (last != null && last < start) throw AppException.Validation("Das Enddatum liegt vor dem Startdatum")
    val severalDays = last != null && last > start
    if (to != null) checkEndTime(from, to, severalDays)
    return Schedule(start, from, last.takeIf { severalDays }, to)
}

private fun checkEndTime(
    from: LocalTime?,
    to: LocalTime,
    severalDays: Boolean,
) {
    if (from == null) throw AppException.Validation("Eine Endzeit braucht eine Startzeit")
    if (!severalDays && to <= from) throw AppException.Validation("Die Endzeit liegt nicht nach der Startzeit")
}
