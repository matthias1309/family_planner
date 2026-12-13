package de.familyplanner.android.feature.calendar.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.calendar.domain.DeleteEntryUseCase
import de.familyplanner.android.feature.calendar.domain.EntryDetail
import de.familyplanner.android.feature.calendar.domain.LoadEntryUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ein Koin-Parameter. */
data class EntryDetailArgs(
    val entryId: String,
)

data class EntryDetailUiState(
    val detail: EntryDetail? = null,
    val isParent: Boolean = false,
    val isLoading: Boolean = true,
    val error: AppError? = null,
    val isBusy: Boolean = false,
    val isConfirmingDelete: Boolean = false,
    val isDeleted: Boolean = false,
) {
    /** Nur Eltern, nur freie Termine und nur mit Verbindung (REQ-CAL-002, REQ-CAL-004). */
    val canEdit: Boolean get() = isParent && detail?.let { it.entry.isFree && !it.isOffline } == true
}

sealed interface EntryDetailEvent {
    data object Refresh : EntryDetailEvent

    data object AskDelete : EntryDetailEvent

    data object ConfirmDelete : EntryDetailEvent

    data object DismissDialog : EntryDetailEvent
}

class EntryDetailViewModel(
    private val args: EntryDetailArgs,
    private val sessions: SessionStore,
    private val load: LoadEntryUseCase,
    private val deleteEntry: DeleteEntryUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(EntryDetailUiState())
    val state: StateFlow<EntryDetailUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun onEvent(event: EntryDetailEvent) {
        when (event) {
            EntryDetailEvent.Refresh -> refresh()
            EntryDetailEvent.AskDelete -> _state.update { it.copy(isConfirmingDelete = true) }
            EntryDetailEvent.ConfirmDelete -> delete()
            EntryDetailEvent.DismissDialog -> _state.update { it.copy(isConfirmingDelete = false) }
        }
    }

    private fun refresh() {
        val session = sessions.current ?: return
        loadJob?.cancel()
        _state.update { it.copy(isParent = session.role == Role.PARENT, isLoading = true, error = null) }
        loadJob =
            viewModelScope.launch {
                when (val result = load(args.entryId)) {
                    is ApiResult.Success -> _state.update { it.copy(isLoading = false, detail = result.data) }
                    is ApiResult.Failure ->
                        _state.update {
                            // Ein verschwundener Termin wird nicht weiter angezeigt.
                            val kept = it.detail.takeUnless { result.error == AppError.NotFound }
                            it.copy(isLoading = false, detail = kept, error = result.error)
                        }
                }
            }
    }

    private fun delete() {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, isConfirmingDelete = false, error = null) }
        viewModelScope.launch {
            val result = deleteEntry(args.entryId)
            _state.update {
                // „Nicht gefunden“ heißt: schon gelöscht.
                val error = (result as? ApiResult.Failure)?.error.takeUnless { e -> e == AppError.NotFound }
                it.copy(isBusy = false, error = error, isDeleted = error == null)
            }
        }
    }
}
