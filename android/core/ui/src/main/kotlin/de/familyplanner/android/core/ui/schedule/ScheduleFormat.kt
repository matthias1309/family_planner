package de.familyplanner.android.core.ui.schedule

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val ALL_DAY = "ganztägig"
private val DayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EE dd.MM.", Locale.GERMANY)
private val WeekdayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EE", Locale.GERMANY)
private val ClockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)

/** „Sa. 19.12.“ */
fun formatDayHeader(date: LocalDate): String = DayFormat.format(date)

/** „Sa.“ */
fun formatShortWeekday(date: LocalDate): String = WeekdayFormat.format(date)

/** „14:00“ */
fun formatClock(time: LocalTime): String = ClockFormat.format(time)

/** „14:00“, „14:00–16:00“ (nur eintägig) oder „ganztägig“. */
fun formatScheduleTime(schedule: Schedule): String {
    val start = schedule.startTime ?: return ALL_DAY
    val end = schedule.endTime.takeIf { schedule.endDate == null } ?: return formatClock(start)
    return "${formatClock(start)}–${formatClock(end)}"
}

/** „Sa. 19.12. 14:00“, „Sa. 19.12.–So. 20.12.“, „Sa. 19.12. 14:00 – So. 20.12. 16:00“. */
fun formatSchedule(schedule: Schedule): String {
    val first = formatDayHeader(schedule.startDate)
    val last = schedule.endDate?.let(::formatDayHeader)
    val start = schedule.startTime
    return when {
        start == null -> if (last == null) first else "$first–$last"
        last == null -> "$first ${formatScheduleTime(schedule)}"
        else -> listOfNotNull("$first ${formatClock(start)} – $last", schedule.endTime?.let(::formatClock)).joinToString(" ")
    }
}
