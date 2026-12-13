package de.familyplanner.android.feature.calendar.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.feature.calendar.domain.CalendarLoad
import de.familyplanner.android.feature.calendar.domain.CalendarSnapshot
import de.familyplanner.android.feature.calendar.domain.LoadCalendarUseCase
import de.familyplanner.android.feature.calendar.domain.Members
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

enum class CalendarMode { LIST, MONTH }

data class CalendarUiState(
    val today: LocalDate,
    val month: YearMonth = YearMonth.from(today),
    val selectedDay: LocalDate = today,
    val snapshot: CalendarSnapshot? = null,
    val isParent: Boolean = false,
    val mode: CalendarMode = CalendarMode.LIST,
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    /** Gezeigt wird der gespeicherte Stand, die Server-Antwort steht noch aus. */
    val isRefreshingStored: Boolean = false,
    val error: AppError? = null,
) {
    val members: Members get() = snapshot?.members.orEmpty()

    /** Schreiben nur für Eltern und nur mit aktuellem Stand (REQ-CAL-002, REQ-CAL-004). */
    val canAct: Boolean get() = isParent && !isOffline && !isRefreshingStored
}

sealed interface CalendarEvent {
    data object Refresh : CalendarEvent

    data class SetMode(
        val mode: CalendarMode,
    ) : CalendarEvent

    data class ShowMonth(
        val month: YearMonth,
    ) : CalendarEvent

    data class SelectDay(
        val day: LocalDate,
    ) : CalendarEvent
}

class CalendarViewModel(
    private val sessions: SessionStore,
    private val load: LoadCalendarUseCase,
    private val clock: Clock = Clock.system(BerlinZone),
) : ViewModel() {
    private val _state = MutableStateFlow(CalendarUiState(today = LocalDate.now(clock)))
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun onEvent(event: CalendarEvent) {
        when (event) {
            CalendarEvent.Refresh -> refresh()
            is CalendarEvent.SetMode -> _state.update { it.copy(mode = event.mode) }
            is CalendarEvent.ShowMonth -> showMonth(event.month)
            is CalendarEvent.SelectDay -> _state.update { it.copy(selectedDay = event.day) }
        }
    }

    private fun showMonth(month: YearMonth) =
        _state.update {
            val day = if (month == YearMonth.from(it.today)) it.today else month.atDay(1)
            it.copy(month = month, selectedDay = day)
        }

    private fun refresh() {
        val session = sessions.current ?: return
        loadJob?.cancel()
        val today = LocalDate.now(clock)
        _state.update {
            // Nach einem Tageswechsel wieder bei heute anfangen.
            val base = if (it.today == today) it else it.copy(today = today, month = YearMonth.from(today), selectedDay = today)
            base.copy(isParent = session.role == Role.PARENT, isLoading = true, error = null)
        }
        loadJob =
            viewModelScope.launch {
                launch { showStored() }
                show(load())
            }
    }

    /**
     * Zeigt den gespeicherten Stand, solange die Antwort fehlt: beim ersten Laden und wenn er sich seit der
     * Anzeige geändert hat (gelöschter Eintrag, ADR-0018). Eine schnellere Antwort gewinnt.
     */
    private suspend fun showStored() {
        val stored = load.stored() ?: return
        _state.update {
            val shown = it.snapshot
            when {
                !it.isLoading -> it
                shown == null -> it.copy(snapshot = stored, isRefreshingStored = true)
                stored.syncedAt >= shown.syncedAt -> it.copy(snapshot = stored)
                else -> it
            }
        }
    }

    private fun show(result: CalendarLoad) =
        _state.update {
            val done = it.copy(isLoading = false, isRefreshingStored = false)
            when (result) {
                is CalendarLoad.Fresh -> done.copy(snapshot = result.snapshot, isOffline = false)
                is CalendarLoad.Cached -> done.copy(snapshot = result.snapshot, isOffline = true)
                // Abgelehnte Anmeldung: den gespeicherten Stand nicht weiter zeigen.
                is CalendarLoad.Failed -> {
                    val kept = done.snapshot.takeUnless { result.error == AppError.Unauthorized }
                    done.copy(snapshot = kept, isOffline = kept != null, error = result.error)
                }
            }
        }
}
