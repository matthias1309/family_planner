package de.familyplanner.android.feature.leisure.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.leisure.domain.DeleteIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaDetail
import de.familyplanner.android.feature.leisure.domain.LoadIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.ReviewIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.VoteIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.CancelActivityUseCase
import de.familyplanner.android.feature.leisure.ui.Rejection
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ein Koin-Parameter. */
data class IdeaDetailArgs(
    val ideaId: String,
)

data class IdeaDetailUiState(
    val detail: IdeaDetail? = null,
    val memberId: String = "",
    val isParent: Boolean = false,
    val isLoading: Boolean = true,
    val error: AppError? = null,
    val isStale: Boolean = false,
    val isBusy: Boolean = false,
    val rejecting: Rejection? = null,
    val isConfirmingDelete: Boolean = false,
    val isDeleted: Boolean = false,
    /** Termin, dessen Absage bestätigt werden soll. */
    val cancelling: Activity? = null,
)

sealed interface IdeaDetailEvent {
    data object Refresh : IdeaDetailEvent

    data object ToggleVote : IdeaDetailEvent

    data object Approve : IdeaDetailEvent

    data object StartReject : IdeaDetailEvent

    data class RejectReasonChanged(
        val text: String,
    ) : IdeaDetailEvent

    data object ConfirmReject : IdeaDetailEvent

    data object AskDelete : IdeaDetailEvent

    data object ConfirmDelete : IdeaDetailEvent

    data object DismissDialog : IdeaDetailEvent

    data class AskCancel(
        val activity: Activity,
    ) : IdeaDetailEvent

    data object ConfirmCancel : IdeaDetailEvent
}

/** Aktionen auf der Detailseite. */
class IdeaActions(
    val delete: DeleteIdeaUseCase,
    val review: ReviewIdeaUseCase,
    val vote: VoteIdeaUseCase,
    val cancel: CancelActivityUseCase,
)

class IdeaDetailViewModel(
    private val args: IdeaDetailArgs,
    private val sessions: SessionStore,
    private val load: LoadIdeaUseCase,
    private val actions: IdeaActions,
) : ViewModel() {
    private val _state = MutableStateFlow(IdeaDetailUiState())
    val state: StateFlow<IdeaDetailUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun onEvent(event: IdeaDetailEvent) {
        val idea = _state.value.detail?.idea
        when (event) {
            IdeaDetailEvent.Refresh -> refresh()
            IdeaDetailEvent.ToggleVote -> idea?.let(::toggleVote)
            IdeaDetailEvent.Approve -> idea?.let { seen -> reviewIdea { actions.review.approve(seen) } }
            IdeaDetailEvent.StartReject -> idea?.let { seen -> _state.update { it.copy(rejecting = Rejection(seen)) } }
            is IdeaDetailEvent.RejectReasonChanged -> changeReason(event.text)
            IdeaDetailEvent.ConfirmReject -> confirmReject()
            IdeaDetailEvent.AskDelete -> _state.update { it.copy(isConfirmingDelete = true) }
            IdeaDetailEvent.ConfirmDelete -> delete()
            IdeaDetailEvent.DismissDialog -> closeDialogs()
            is IdeaDetailEvent.AskCancel -> _state.update { it.copy(cancelling = event.activity) }
            IdeaDetailEvent.ConfirmCancel -> _state.value.cancelling?.let(::cancel)
        }
    }

    private fun confirmReject() {
        val open = _state.value.rejecting ?: return
        reviewIdea { actions.review.reject(open.idea, open.reason) }
    }

    private fun closeDialogs() = _state.update { it.copy(rejecting = null, isConfirmingDelete = false, cancelling = null) }

    private fun changeReason(text: String) = _state.update { it.copy(rejecting = it.rejecting?.withReason(text)) }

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
                when (val result = load(args.ideaId)) {
                    is ApiResult.Success ->
                        _state.update { it.copy(isLoading = false, detail = result.data.keepingDates(it.detail)) }
                    is ApiResult.Failure ->
                        _state.update {
                            // Eine verschwundene Idee wird nicht weiter angezeigt.
                            val kept = it.detail.takeUnless { result.error == AppError.NotFound }
                            it.copy(isLoading = false, detail = kept, error = result.error)
                        }
                }
            }
    }

    private fun toggleVote(idea: Idea) =
        act(
            { actions.vote.toggle(idea, _state.value.memberId) },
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
                replace(decided)
                _state.update { s -> s.copy(rejecting = null) }
                refresh()
            },
            onFailure = ::reviewFailed,
        )

    private fun replace(changed: Idea) = _state.update { it.copy(detail = it.detail?.copy(idea = changed)) }

    private fun delete() =
        act(
            { actions.delete(args.ideaId) },
            onSuccess = { _state.update { it.copy(isDeleted = true) } },
            onFailure = ::fail,
        )

    private fun cancel(activity: Activity) =
        act(
            { actions.cancel(activity.id) },
            onSuccess = { cancelled ->
                _state.update { s ->
                    s.copy(detail = s.detail?.let { d -> d.copy(activities = d.activities.filterNot { it.id == cancelled.id }) })
                }
                refresh()
            },
            onFailure = ::fail,
        )

    /** Nur eine Aktion gleichzeitig. */
    private fun <T> act(
        call: suspend () -> ApiResult<T>,
        onSuccess: (T) -> Unit,
        onFailure: (AppError) -> Unit,
    ) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null, isStale = false, isConfirmingDelete = false, cancelling = null) }
        viewModelScope.launch {
            val result = call()
            _state.update { it.copy(isBusy = false) }
            when (result) {
                is ApiResult.Success -> onSuccess(result.data)
                is ApiResult.Failure -> onFailure(result.error)
            }
        }
    }

    private fun reviewFailed(error: AppError) {
        when {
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

/** Scheitert nur der Abruf der Termine, bleiben die schon gezeigten stehen. */
private fun IdeaDetail.keepingDates(shown: IdeaDetail?) =
    if (activitiesError == null) this else copy(activities = shown?.activities.orEmpty())
