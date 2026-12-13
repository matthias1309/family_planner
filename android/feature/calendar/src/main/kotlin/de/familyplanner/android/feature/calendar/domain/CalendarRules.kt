package de.familyplanner.android.feature.calendar.domain

import de.familyplanner.android.core.ui.schedule.ScheduleOrder
import java.time.LocalDate
import java.time.YearMonth

/** Ab dem Ersten des laufenden Monats zwölf Monate; bleibt unter der 366-Tage-Grenze des Servers. */
fun calendarWindow(today: LocalDate): CalendarWindow {
    val from = today.withDayOfMonth(1)
    return CalendarWindow(from, from.plusMonths(CalendarLimits.WINDOW_MONTHS).minusDays(1))
}

/** Wie im Backend: nach Termin, dann Titel, dann `id`. */
private val EntryOrder: Comparator<CalendarEntry> =
    Comparator<CalendarEntry> { a, b -> ScheduleOrder.compare(a.schedule, b.schedule) }
        .thenBy { it.title }
        .thenBy { it.id }

fun upcoming(
    entries: List<CalendarEntry>,
    today: LocalDate,
): List<CalendarEntry> = entries.filter { it.schedule.isUpcoming(today) }.sortedWith(EntryOrder)

/** Kommende Einträge je Tag; ein schon laufender mehrtägiger steht unter heute (REQ-CAL-001). */
fun groupByStartDay(
    entries: List<CalendarEntry>,
    today: LocalDate,
): List<Pair<LocalDate, List<CalendarEntry>>> = upcoming(entries, today).groupBy { maxOf(it.schedule.startDate, today) }.toList()

fun entriesOn(
    entries: List<CalendarEntry>,
    day: LocalDate,
): List<CalendarEntry> = entries.filter { it.schedule.touches(day) }.sortedWith(EntryOrder)

/** Zahl der Einträge je Tag des Monats; Tage ohne Eintrag fehlen. */
fun entryCounts(
    entries: List<CalendarEntry>,
    month: YearMonth,
): Map<LocalDate, Int> =
    (1..month.lengthOfMonth())
        .map(month::atDay)
        .associateWith { day -> entries.count { it.schedule.touches(day) } }
        .filterValues { it > 0 }

/** Mein nächster Termin innerhalb der nächsten [CalendarLimits.NEXT_DAYS] Tage, heute eingeschlossen (REQ-CAL-005). */
fun nextForMember(
    entries: List<CalendarEntry>,
    memberId: String,
    today: LocalDate,
): CalendarEntry? {
    val lastDay = today.plusDays(CalendarLimits.NEXT_DAYS - 1)
    return upcoming(entries, today).firstOrNull { memberId in it.participantIds && !it.schedule.startDate.isAfter(lastDay) }
}

/** Blätterbare Monate: die des Fensters, aber keine vergangenen. */
fun months(
    window: CalendarWindow,
    today: LocalDate,
): List<YearMonth> {
    val last = YearMonth.from(window.to)
    val first = maxOf(YearMonth.from(window.from), YearMonth.from(today))
    return generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= last }.toList()
}
