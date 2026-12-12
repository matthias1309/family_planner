package de.familyplanner.android.feature.leisure.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaBoard
import de.familyplanner.android.feature.leisure.domain.IdeaFilter
import de.familyplanner.android.feature.leisure.domain.IdeaSections
import de.familyplanner.android.feature.leisure.domain.LoadIdeaBoardUseCase
import de.familyplanner.android.feature.leisure.domain.ReviewIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.VoteIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.byPopularity
import de.familyplanner.android.feature.leisure.domain.ideaSections
import de.familyplanner.android.feature.leisure.ui.Rejection
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IdeaListUiState(
    val board: IdeaBoard? = null,
    val memberId: String = "",
    val isParent: Boolean = false,
    val filter: IdeaFilter = IdeaFilter(),
    val isLoading: Boolean = true,
    val error: AppError? = null,
    /** Freigeben/Ablehnen traf einen veralteten Stand (409). */
    val isStale: Boolean = false,
    val isBusy: Boolean = false,
    val rejecting: Rejection? = null,
) {
    val sections: IdeaSections? get() = board?.let { ideaSections(it.ideas, memberId, isParent, filter) }
}

sealed interface IdeaListEvent {
    data object Refresh : IdeaListEvent

    data class SetFilter(
        val filter: IdeaFilter,
    ) : IdeaListEvent

    data class ToggleVote(
        val idea: Idea,
    ) : IdeaListEvent

    data class Approve(
        val idea: Idea,
    ) : IdeaListEvent

    data class StartReject(
        val idea: Idea,
    ) : IdeaListEvent

    data class RejectReasonChanged(
        val text: String,
    ) : IdeaListEvent

    data object ConfirmReject : IdeaListEvent

    data object DismissDialog : IdeaListEvent
}

class IdeaListViewModel(
    private val sessions: SessionStore,
    private val load: LoadIdeaBoardUseCase,
    private val review: ReviewIdeaUseCase,
    private val vote: VoteIdeaUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(IdeaListUiState())
    val state: StateFlow<IdeaListUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun onEvent(event: IdeaListEvent) {
        when (event) {
            IdeaListEvent.Refresh -> refresh()
            is IdeaListEvent.SetFilter -> _state.update { it.copy(filter = event.filter) }
            is IdeaListEvent.ToggleVote -> toggleVote(event.idea)
            is IdeaListEvent.Approve -> reviewIdea { review.approve(event.idea) }
            is IdeaListEvent.StartReject -> _state.update { it.copy(rejecting = Rejection(event.idea)) }
            is IdeaListEvent.RejectReasonChanged ->
                _state.update { it.copy(rejecting = it.rejecting?.withReason(event.text)) }
            IdeaListEvent.ConfirmReject ->
                _state.value.rejecting?.let { open -> reviewIdea { review.reject(open.idea, open.reason) } }
            IdeaListEvent.DismissDialog -> _state.update { it.copy(rejecting = null) }
        }
    }

    private fun refresh() {
        val session = sessions.current ?: return
        loadJob?.cancel()
        _state.update {
            it.copy(
                memberId = session.memberId,
                isParent = session.role == Role.PARENT,
                isLoading = true,
                error = null,
                isStale = false,
            )
        }
        loadJob =
            viewModelScope.launch {
                when (val result = load()) {
                    is ApiResult.Success -> _state.update { it.copy(isLoading = false, board = result.data) }
                    is ApiResult.Failure -> _state.update { it.copy(isLoading = false, error = result.error) }
                }
            }
    }

    private fun toggleVote(idea: Idea) =
        act(
            { vote.toggle(idea, _state.value.memberId) },
            onSuccess = { changed ->
                replace(changed)
                // Ein vor der Aktion begonnenes Laden würde die Antwort wieder überschreiben.
                if (_state.value.isLoading) refresh()
            },
            onFailure = ::fail,
        )

    private fun reviewIdea(call: suspend () -> ApiResult<Idea>) =
        act(
            call,
            onSuccess = { decided ->
                // Sofort übernehmen: Scheitert das Neuladen, darf die Idee nicht weiter als wartend erscheinen.
                replace(decided)
                _state.update { s -> s.copy(rejecting = null) }
                refresh()
            },
            onFailure = ::reviewFailed,
        )

    /** Nur eine Aktion gleichzeitig. */
    private fun act(
        call: suspend () -> ApiResult<Idea>,
        onSuccess: (Idea) -> Unit,
        onFailure: (AppError) -> Unit,
    ) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null, isStale = false) }
        viewModelScope.launch {
            val result = call()
            _state.update { it.copy(isBusy = false) }
            when (result) {
                is ApiResult.Success -> onSuccess(result.data)
                is ApiResult.Failure -> onFailure(result.error)
            }
        }
    }

    // Die Serverantwort ersetzt die Idee; neu sortiert wird lokal, ohne weiteren Request.
    private fun replace(changed: Idea) =
        _state.update { s ->
            val board = s.board ?: return@update s
            val ideas = board.ideas.map { if (it.id == changed.id) changed else it }.byPopularity()
            s.copy(board = board.copy(ideas = ideas))
        }

    private fun reviewFailed(error: AppError) {
        when {
            // Validierungsfehler bleiben im Dialog.
            error is AppError.Validation && _state.value.rejecting != null ->
                _state.update { it.copy(rejecting = it.rejecting?.copy(error = error)) }
            error is AppError.Conflict -> {
                refresh()
                _state.update { it.copy(rejecting = null, isStale = true) }
            }
            else -> {
                _state.update { it.copy(rejecting = null) }
                fail(error)
            }
        }
    }

    /** Bei Konflikt/Nicht gefunden wird neu geladen. */
    private fun fail(error: AppError) {
        if (error is AppError.Conflict || error is AppError.NotFound) refresh()
        _state.update { it.copy(error = error) }
    }
}
