package de.familyplanner.calendar

import de.familyplanner.calendar.entry.CalendarEntryRepository
import de.familyplanner.calendar.entry.CalendarService
import de.familyplanner.calendar.entry.ScheduleEventHandler
import de.familyplanner.calendar.persistence.ExposedCalendarEntryRepository
import org.koin.dsl.module
import java.time.Clock

/** Cursor name of the calendar; must stay stable across releases. */
const val CALENDAR_SUBSCRIBER = "calendar.entries"

/** `Database` and `MemberRepository` come from `coreModule`. */
fun calendarModule(clock: Clock) =
    module {
        single<CalendarEntryRepository> { ExposedCalendarEntryRepository(get()) }
        single { CalendarService(get(), get(), clock) }
        single { ScheduleEventHandler(get(), get()) }
    }
