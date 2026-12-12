package de.familyplanner.android.feature.leisure.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDraft
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.IdeaSetting
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.LeisureLimits
import de.familyplanner.android.feature.leisure.domain.LoadIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.SaveIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.takeWhole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [ideaId] `null` = neue Idee. Ein Koin-Parameter. */
data class IdeaEditArgs(
    val ideaId: String? = null,
)

data class IdeaEditUiState(
    val draft: IdeaDraft,
    val isChild: Boolean = false,
    val wasRejected: Boolean = false,
    val isLoading: Boolean = false,
    val loadError: AppError? = null,
    val isSaving: Boolean = false,
    val error: AppError? = null,
    val isSaved: Boolean = false,
) {
    val isNew: Boolean get() = draft.ideaId == null

    /** Ohne geladene Idee gesperrt, sonst überschriebe das Laden die Eingaben. */
    val isEditable: Boolean get() = !isLoading && loadError == null
    val canSave: Boolean get() = isEditable && !isSaving && draft.canSubmit
}

sealed interface IdeaEditEvent {
    data class TitleChanged(
        val text: String,
    ) : IdeaEditEvent

    data class EmojiChanged(
        val text: String,
    ) : IdeaEditEvent

    data class NoteChanged(
        val text: String,
    ) : IdeaEditEvent

    data class LinkChanged(
        val text: String,
    ) : IdeaEditEvent

    data class SettingChanged(
        val value: IdeaSetting,
    ) : IdeaEditEvent

    data class CostChanged(
        val value: IdeaCost,
    ) : IdeaEditEvent

    data class DurationChanged(
        val value: IdeaDuration,
    ) : IdeaEditEvent

    data object Save : IdeaEditEvent

    data object Retry : IdeaEditEvent
}

class IdeaEditViewModel(
    private val args: IdeaEditArgs,
    sessions: SessionStore,
    private val load: LoadIdeaUseCase,
    private val saveIdea: SaveIdeaUseCase,
) : ViewModel() {
    private val _state =
        MutableStateFlow(
            IdeaEditUiState(
                draft = IdeaDraft(ideaId = args.ideaId),
                isChild = sessions.current?.role == Role.CHILD,
                isLoading = args.ideaId != null,
            ),
        )
    val state: StateFlow<IdeaEditUiState> = _state.asStateFlow()

    init {
        loadExisting()
    }

    fun onEvent(event: IdeaEditEvent) {
        when (event) {
            is IdeaEditEvent.TitleChanged -> edit { it.copy(title = event.text.takeWhole(LeisureLimits.TITLE_MAX)) }
            is IdeaEditEvent.EmojiChanged -> edit { it.copy(emoji = event.text.takeWhole(LeisureLimits.EMOJI_MAX)) }
            is IdeaEditEvent.NoteChanged -> edit { it.copy(note = event.text.takeWhole(LeisureLimits.NOTE_MAX)) }
            is IdeaEditEvent.LinkChanged -> edit { it.copy(link = event.text.takeWhole(LeisureLimits.LINK_MAX)) }
            // Erneutes Antippen wählt ab („keine Angabe“).
            is IdeaEditEvent.SettingChanged -> edit { it.copy(setting = event.value.takeIf { v -> v != it.setting }) }
            is IdeaEditEvent.CostChanged -> edit { it.copy(cost = event.value.takeIf { v -> v != it.cost }) }
            is IdeaEditEvent.DurationChanged -> edit { it.copy(duration = event.value.takeIf { v -> v != it.duration }) }
            IdeaEditEvent.Save -> save()
            IdeaEditEvent.Retry -> loadExisting()
        }
    }

    private fun edit(change: (IdeaDraft) -> IdeaDraft) = _state.update { it.copy(draft = change(it.draft), error = null) }

    private fun loadExisting() {
        val id = args.ideaId ?: return
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = load(id)) {
                is ApiResult.Success ->
                    _state.update {
                        val idea = result.data.idea
                        it.copy(isLoading = false, draft = IdeaDraft.of(idea), wasRejected = idea.status == IdeaStatus.REJECTED)
                    }
                is ApiResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
            }
        }
    }

    private fun save() {
        val current = _state.value
        if (!current.canSave) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            when (val result = saveIdea(current.draft)) {
                is ApiResult.Success -> _state.update { it.copy(isSaving = false, isSaved = true) }
                is ApiResult.Failure -> _state.update { it.copy(isSaving = false, error = result.error) }
            }
        }
    }
}
