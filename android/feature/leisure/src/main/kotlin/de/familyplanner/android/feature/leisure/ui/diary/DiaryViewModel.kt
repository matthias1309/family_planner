package de.familyplanner.android.feature.leisure.ui.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.diary.CompleteActivityUseCase
import de.familyplanner.android.feature.leisure.domain.diary.DiaryBoard
import de.familyplanner.android.feature.leisure.domain.diary.LoadDiaryUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Offener Erledigt-Dialog; [error] bleibt im Dialog. */
data class CompletionDraft(
    val activity: Activity,
    val participantIds: List<String>,
    val error: AppError? = null,
)

data class DiaryUiState(
    val board: DiaryBoard? = null,
    val isParent: Boolean = false,
    val isLoading: Boolean = true,
    val error: AppError? = null,
    val isBusy: Boolean = false,
    val completing: CompletionDraft? = null,
)

sealed interface DiaryEvent {
    data object Refresh : DiaryEvent

    data class StartComplete(
        val activity: Activity,
    ) : DiaryEvent

    data class CompletionParticipantsChanged(
        val ids: List<String>,
    ) : DiaryEvent

    data object ConfirmComplete : DiaryEvent

    data object DismissDialog : DiaryEvent
}

class DiaryViewModel(
    private val sessions: SessionStore,
    private val load: LoadDiaryUseCase,
    private val complete: CompleteActivityUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(DiaryUiState())
    val state: StateFlow<DiaryUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun onEvent(event: DiaryEvent) {
        when (event) {
            DiaryEvent.Refresh -> refresh()
            is DiaryEvent.StartComplete -> startComplete(event.activity)
            is DiaryEvent.CompletionParticipantsChanged ->
                _state.update { it.copy(completing = it.completing?.copy(participantIds = event.ids, error = null)) }
            DiaryEvent.ConfirmComplete -> confirmComplete()
            // Ein schon gesendetes Erledigen lässt sich nicht abbrechen.
            DiaryEvent.DismissDialog -> _state.update { if (it.isBusy) it else it.copy(completing = null) }
        }
    }

    private fun startComplete(activity: Activity) =
        _state.update { s ->
            // Ein inzwischen gelöschtes Mitglied nicht vorschlagen.
            val members =
                s.board
                    ?.members
                    .orEmpty()
                    .map { it.first }
            val ids = activity.participantIds.filter { members.isEmpty() || it in members }
            s.copy(completing = CompletionDraft(activity, ids))
        }

    private fun refresh() {
        val session = sessions.current ?: return
        loadJob?.cancel()
        val isParent = session.role == Role.PARENT
        _state.update { it.copy(isParent = isParent, isLoading = true, error = null) }
        loadJob =
            viewModelScope.launch {
                when (val result = load(isParent)) {
                    is ApiResult.Success -> _state.update { it.copy(isLoading = false, board = result.data) }
                    is ApiResult.Failure -> _state.update { it.copy(isLoading = false, error = result.error) }
                }
            }
    }

    /** Nur eine Aktion gleichzeitig. */
    private fun confirmComplete() {
        val draft = _state.value.completing ?: return
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            val result = complete(draft.activity.id, draft.participantIds)
            _state.update { it.copy(isBusy = false) }
            when (result) {
                is ApiResult.Success -> {
                    _state.update { it.copy(completing = null) }
                    refresh()
                }
                is ApiResult.Failure -> completionFailed(result.error)
            }
        }
    }

    private fun completionFailed(error: AppError) {
        if (error is AppError.Validation) {
            _state.update { it.copy(completing = it.completing?.copy(error = error)) }
            return
        }
        _state.update { it.copy(completing = null) }
        // Der Termin wurde inzwischen erledigt oder abgesagt.
        if (error is AppError.Conflict || error is AppError.NotFound) refresh()
        _state.update { it.copy(error = error) }
    }
}
