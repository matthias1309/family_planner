package de.familyplanner.android.core.ui.schedule

import de.familyplanner.android.core.data.AppError
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Grenzen und Vorbelegungen wie im Backend (`core/time/Schedule.kt`). */
object ScheduleLimits {
    const val PARTICIPANTS_MAX = 20
    val DEFAULT_START: LocalTime = LocalTime.of(14, 0)
    val DEFAULT_END: LocalTime = LocalTime.of(16, 0)
}

/** Lokale Daten in Europe/Berlin; ohne [startTime] ganztägig (ADR-0022). */
data class Schedule(
    val startDate: LocalDate,
    val startTime: LocalTime?,
    val endDate: LocalDate?,
    val endTime: LocalTime?,
) {
    val lastDate: LocalDate get() = endDate ?: startDate
    val isAllDay: Boolean get() = startTime == null

    fun touches(day: LocalDate): Boolean = !startDate.isAfter(day) && !lastDate.isBefore(day)

    fun isUpcoming(today: LocalDate): Boolean = !lastDate.isBefore(today)
}

/** Wie im Backend: Startdatum, ganztägig zuerst, dann Startzeit. */
val ScheduleOrder: Comparator<Schedule> =
    compareBy<Schedule> { it.startDate }.thenBy(nullsFirst<LocalTime>()) { it.startTime }

/** Formularstand; Schalter statt `null`, damit ein abgewählter Wert beim Wiedereinschalten erhalten bleibt. */
data class ScheduleDraft(
    val startDate: LocalDate,
    val hasEndDate: Boolean = false,
    val endDate: LocalDate = startDate,
    val hasStartTime: Boolean = false,
    val startTime: LocalTime = ScheduleLimits.DEFAULT_START,
    val hasEndTime: Boolean = false,
    val endTime: LocalTime = ScheduleLimits.DEFAULT_END,
    val participantIds: List<String> = emptyList(),
) {
    val isSeveralDays: Boolean get() = hasEndDate && endDate > startDate

    /** Verschiebt den Beginn und behält die Länge. */
    fun withStartDate(date: LocalDate): ScheduleDraft =
        copy(startDate = date, endDate = date.plusDays(maxOf(0, ChronoUnit.DAYS.between(startDate, endDate))))

    /** Wie im Backend: Enddatum gleich Startdatum ist eintägig; Endzeit nur mit Startzeit. */
    fun toSchedule(): Schedule =
        Schedule(
            startDate = startDate,
            startTime = startTime.takeIf { hasStartTime },
            endDate = endDate.takeIf { isSeveralDays },
            endTime = endTime.takeIf { hasStartTime && hasEndTime },
        )

    companion object {
        fun of(
            schedule: Schedule,
            participantIds: List<String>,
        ) = ScheduleDraft(
            startDate = schedule.startDate,
            hasEndDate = schedule.endDate != null,
            endDate = schedule.lastDate,
            hasStartTime = schedule.startTime != null,
            startTime = schedule.startTime ?: ScheduleLimits.DEFAULT_START,
            hasEndTime = schedule.endTime != null,
            endTime = schedule.endTime ?: ScheduleLimits.DEFAULT_END,
            participantIds = participantIds,
        )
    }
}

/** `null` = gültig; Texte wie im Backend. */
fun validateSchedule(draft: ScheduleDraft): AppError.Validation? =
    when {
        draft.hasEndDate && draft.endDate < draft.startDate -> AppError.Validation("Das Enddatum liegt vor dem Startdatum")
        draft.hasEndTime && !draft.hasStartTime -> AppError.Validation("Eine Endzeit braucht eine Startzeit")
        draft.hasEndTime && !draft.isSeveralDays && draft.endTime <= draft.startTime ->
            AppError.Validation("Die Endzeit liegt nicht nach der Startzeit")
        draft.participantIds.isEmpty() -> AppError.Validation("Mindestens eine Person muss teilnehmen")
        draft.participantIds.size > ScheduleLimits.PARTICIPANTS_MAX ->
            AppError.Validation("Höchstens ${ScheduleLimits.PARTICIPANTS_MAX} Personen können teilnehmen")
        else -> null
    }

/** Heute, wenn heute Samstag ist, sonst der nächste Samstag (Vorbelegung Einplanen). */
fun nextSaturday(today: LocalDate): LocalDate = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
