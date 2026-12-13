package de.familyplanner.android.feature.calendar.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.CalendarLoad
import de.familyplanner.android.feature.calendar.domain.CalendarSnapshot
import de.familyplanner.android.feature.calendar.domain.LoadCalendarUseCase
import de.familyplanner.android.feature.calendar.domain.nextForMember
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** Mein nächster Termin für „Heute“ (REQ-CAL-005); ohne [entry] gibt es keine Karte. */
data class TodayNextUiState(
    val today: LocalDate,
    val entry: CalendarEntry? = null,
)

class TodayNextViewModel(
    private val sessions: SessionStore,
    private val load: LoadCalendarUseCase,
    private val clock: Clock = Clock.system(BerlinZone),
) : ViewModel() {
    private val _state = MutableStateFlow(TodayNextUiState(LocalDate.now(clock)))
    val state: StateFlow<TodayNextUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun refresh() {
        loadJob?.cancel()
        loadJob =
            viewModelScope.launch {
                load.stored()?.let(::show)
                when (val result = load()) {
                    is CalendarLoad.Fresh -> show(result.snapshot)
                    is CalendarLoad.Cached -> show(result.snapshot)
                    is CalendarLoad.Failed -> Unit
                }
            }
    }

    private fun show(snapshot: CalendarSnapshot) {
        val memberId = sessions.current?.memberId ?: return
        val today = LocalDate.now(clock)
        _state.value = TodayNextUiState(today, nextForMember(snapshot.entries, memberId, today))
    }
}
