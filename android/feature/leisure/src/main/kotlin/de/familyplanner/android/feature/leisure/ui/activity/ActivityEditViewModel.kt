package de.familyplanner.android.feature.leisure.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaDetail
import de.familyplanner.android.feature.leisure.domain.LoadIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.MemberDirectory
import de.familyplanner.android.feature.leisure.domain.activity.ActivityActions
import de.familyplanner.android.feature.leisure.domain.activity.initialDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** [activityId] `null` = neu einplanen. Ein Koin-Parameter. */
data class ActivityEditArgs(
    val ideaId: String,
    val activityId: String? = null,
)

data class ActivityEditUiState(
    val draft: ScheduleDraft,
    val isNew: Boolean,
    val idea: Idea? = null,
    /** memberId und Name in Server-Reihenfolge. */
    val members: List<Pair<String, String>> = emptyList(),
    val isLoading: Boolean = true,
    val loadError: AppError? = null,
    val isSaving: Boolean = false,
    val error: AppError? = null,
    val isSaved: Boolean = false,
) {
    val isEditable: Boolean get() = !isLoading && loadError == null
    val canSave: Boolean get() = isEditable && !isSaving
}

sealed interface ActivityEditEvent {
    data class ScheduleChanged(
        val schedule: ScheduleDraft,
    ) : ActivityEditEvent

    data object Save : ActivityEditEvent

    data object Retry : ActivityEditEvent
}

class ActivityEditViewModel(
    private val args: ActivityEditArgs,
    private val loadIdea: LoadIdeaUseCase,
    private val directory: MemberDirectory,
    private val actions: ActivityActions,
    private val clock: Clock = Clock.system(BerlinZone),
) : ViewModel() {
    private val _state =
        MutableStateFlow(ActivityEditUiState(ScheduleDraft(LocalDate.now(clock)), isNew = args.activityId == null))
    val state: StateFlow<ActivityEditUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun onEvent(event: ActivityEditEvent) {
        when (event) {
            is ActivityEditEvent.ScheduleChanged -> _state.update { it.copy(draft = event.schedule, error = null) }
            ActivityEditEvent.Save -> save()
            ActivityEditEvent.Retry -> load()
        }
    }

    private fun load() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            val members =
                when (val result = directory.members()) {
                    is ApiResult.Success -> result.data
                    is ApiResult.Failure -> return@launch failLoad(result.error)
                }
            when (val result = loadIdea(args.ideaId)) {
                is ApiResult.Success -> show(result.data, members)
                is ApiResult.Failure -> failLoad(result.error)
            }
        }
    }

    private fun show(
        detail: IdeaDetail,
        members: List<Pair<String, String>>,
    ) {
        val draft =
            if (args.activityId == null) {
                initialDraft(detail.idea.duration, LocalDate.now(clock), members.map { it.first })
            } else {
                val activity =
                    detail.activities.firstOrNull { it.id == args.activityId }
                        ?: return failLoad(detail.activitiesError ?: AppError.NotFound)
                ScheduleDraft.of(activity.schedule, activity.participantIds)
            }
        _state.update { it.copy(isLoading = false, idea = detail.idea, members = members, draft = draft) }
    }

    private fun failLoad(error: AppError) = _state.update { it.copy(isLoading = false, loadError = error) }

    private fun save() {
        val current = _state.value
        if (!current.canSave) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val id = args.activityId
            val result =
                if (id == null) actions.plan(args.ideaId, current.draft) else actions.reschedule(id, current.draft)
            when (result) {
                is ApiResult.Success -> _state.update { it.copy(isSaving = false, isSaved = true) }
                is ApiResult.Failure -> _state.update { it.copy(isSaving = false, error = result.error) }
            }
        }
    }
}
