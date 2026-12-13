package de.familyplanner.android.feature.leisure.ui.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.takeWhole
import de.familyplanner.android.feature.leisure.domain.LeisureLimits
import de.familyplanner.android.feature.leisure.domain.diary.DeleteDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntry
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntryDetail
import de.familyplanner.android.feature.leisure.domain.diary.LoadDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.Mood
import de.familyplanner.android.feature.leisure.domain.diary.RateDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.ratingOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ein Koin-Parameter. */
data class DiaryEntryArgs(
    val entryId: String,
)

data class DiaryEntryUiState(
    val detail: DiaryEntryDetail? = null,
    val memberId: String = "",
    val isParent: Boolean = false,
    val isLoading: Boolean = true,
    val error: AppError? = null,
    val isBusy: Boolean = false,
    /** Formular, vorbelegt mit der eigenen Bewertung. */
    val mood: Mood? = null,
    val comment: String = "",
    val ratingError: AppError? = null,
    /** Ungespeicherte Eingabe: ein Neuladen überschreibt sie nicht. */
    val isRatingDirty: Boolean = false,
    val isConfirmingDelete: Boolean = false,
    val isDeleted: Boolean = false,
)

sealed interface DiaryEntryEvent {
    data object Refresh : DiaryEntryEvent

    data class MoodSelected(
        val mood: Mood,
    ) : DiaryEntryEvent

    data class CommentChanged(
        val text: String,
    ) : DiaryEntryEvent

    data object SaveRating : DiaryEntryEvent

    data object AskDelete : DiaryEntryEvent

    data object ConfirmDelete : DiaryEntryEvent

    data object DismissDialog : DiaryEntryEvent
}

class DiaryEntryViewModel(
    private val args: DiaryEntryArgs,
    private val sessions: SessionStore,
    private val load: LoadDiaryEntryUseCase,
    private val rate: RateDiaryEntryUseCase,
    private val delete: DeleteDiaryEntryUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(DiaryEntryUiState())
    val state: StateFlow<DiaryEntryUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun onEvent(event: DiaryEntryEvent) {
        when (event) {
            DiaryEntryEvent.Refresh -> refresh()
            is DiaryEntryEvent.MoodSelected -> edit { it.copy(mood = event.mood) }
            is DiaryEntryEvent.CommentChanged ->
                edit { it.copy(comment = event.text.takeWhole(LeisureLimits.RATING_COMMENT_MAX)) }
            DiaryEntryEvent.SaveRating -> saveRating()
            // Kinder dürfen bewerten, aber nicht löschen.
            DiaryEntryEvent.AskDelete -> _state.update { it.copy(isConfirmingDelete = it.isParent) }
            DiaryEntryEvent.ConfirmDelete -> confirmDelete()
            DiaryEntryEvent.DismissDialog -> _state.update { it.copy(isConfirmingDelete = false) }
        }
    }

    private fun edit(change: (DiaryEntryUiState) -> DiaryEntryUiState) =
        _state.update { change(it).copy(isRatingDirty = true, ratingError = null) }

    private fun refresh() {
        val session = sessions.current ?: return
        loadJob?.cancel()
        _state.update {
            it.copy(memberId = session.memberId, isParent = session.role == Role.PARENT, isLoading = true, error = null)
        }
        loadJob =
            viewModelScope.launch {
                when (val result = load(args.entryId)) {
                    is ApiResult.Success ->
                        _state.update { it.copy(isLoading = false, detail = result.data).withOwnRating(result.data.entry) }
                    is ApiResult.Failure ->
                        _state.update {
                            // Ein verschwundener Eintrag wird nicht weiter angezeigt.
                            val kept = it.detail.takeUnless { result.error == AppError.NotFound }
                            it.copy(isLoading = false, detail = kept, error = result.error)
                        }
                }
            }
    }

    private fun saveRating() {
        val form = _state.value
        act({ rate(args.entryId, form.mood, form.comment) }) { rated ->
            _state.update {
                it
                    .copy(detail = it.detail?.copy(entry = rated), isRatingDirty = false)
                    .withOwnRating(rated)
            }
            // Ein vor dem Speichern begonnenes Laden würde die alte Bewertung zurückbringen.
            if (_state.value.isLoading) refresh()
        }
    }

    private fun confirmDelete() {
        if (!_state.value.isConfirmingDelete) return
        act({ delete(args.entryId) }) { _state.update { it.copy(isDeleted = true) } }
    }

    /** Nur eine Aktion gleichzeitig. */
    private fun <T> act(
        call: suspend () -> ApiResult<T>,
        onSuccess: (T) -> Unit,
    ) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null, ratingError = null, isConfirmingDelete = false) }
        viewModelScope.launch {
            val result = call()
            _state.update { it.copy(isBusy = false) }
            when (result) {
                is ApiResult.Success -> onSuccess(result.data)
                is ApiResult.Failure -> fail(result.error)
            }
        }
    }

    private fun fail(error: AppError) {
        if (error is AppError.Validation) {
            _state.update { it.copy(ratingError = error) }
            return
        }
        if (error is AppError.Conflict || error is AppError.NotFound) refresh()
        _state.update { it.copy(error = error) }
    }
}

private fun DiaryEntryUiState.withOwnRating(entry: DiaryEntry): DiaryEntryUiState {
    if (isRatingDirty) return this
    val own = entry.ratingOf(memberId)
    return copy(mood = own?.mood, comment = own?.comment.orEmpty())
}
