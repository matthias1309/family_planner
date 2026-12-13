package de.familyplanner.android.feature.calendar.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.core.ui.takeWhole
import de.familyplanner.android.feature.calendar.domain.CalendarLimits
import de.familyplanner.android.feature.calendar.domain.EntryDraft
import de.familyplanner.android.feature.calendar.domain.LoadEntryUseCase
import de.familyplanner.android.feature.calendar.domain.MemberDirectory
import de.familyplanner.android.feature.calendar.domain.Members
import de.familyplanner.android.feature.calendar.domain.SaveEntryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** [entryId] `null` = neuer Termin. Ein Koin-Parameter. */
data class EntryEditArgs(
    val entryId: String? = null,
)

data class EntryEditUiState(
    val draft: EntryDraft,
    val members: Members = emptyList(),
    val isLoading: Boolean = true,
    val loadError: AppError? = null,
    val isSaving: Boolean = false,
    val error: AppError? = null,
    val isSaved: Boolean = false,
) {
    val isNew: Boolean get() = draft.entryId == null

    /** Ohne geladene Daten gesperrt, sonst überschriebe das Laden die Eingaben. */
    val isEditable: Boolean get() = !isLoading && loadError == null
    val canSave: Boolean get() = isEditable && !isSaving && draft.title.isNotBlank()
}

sealed interface EntryEditEvent {
    data class TitleChanged(
        val text: String,
    ) : EntryEditEvent

    data class EmojiChanged(
        val text: String,
    ) : EntryEditEvent

    data class NoteChanged(
        val text: String,
    ) : EntryEditEvent

    data class ScheduleChanged(
        val schedule: ScheduleDraft,
    ) : EntryEditEvent

    data object Save : EntryEditEvent

    data object Retry : EntryEditEvent
}

class EntryEditViewModel(
    private val args: EntryEditArgs,
    private val loadEntry: LoadEntryUseCase,
    private val directory: MemberDirectory,
    private val saveEntry: SaveEntryUseCase,
    clock: Clock = Clock.system(BerlinZone),
) : ViewModel() {
    private val _state =
        MutableStateFlow(EntryEditUiState(EntryDraft(entryId = args.entryId, schedule = ScheduleDraft(LocalDate.now(clock)))))
    val state: StateFlow<EntryEditUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun onEvent(event: EntryEditEvent) {
        when (event) {
            is EntryEditEvent.TitleChanged -> edit { it.copy(title = event.text.takeWhole(CalendarLimits.TITLE_MAX)) }
            is EntryEditEvent.EmojiChanged -> edit { it.copy(emoji = event.text.takeWhole(CalendarLimits.EMOJI_MAX)) }
            is EntryEditEvent.NoteChanged -> edit { it.copy(note = event.text.takeWhole(CalendarLimits.NOTE_MAX)) }
            is EntryEditEvent.ScheduleChanged -> edit { it.copy(schedule = event.schedule) }
            EntryEditEvent.Save -> save()
            EntryEditEvent.Retry -> load()
        }
    }

    private fun edit(change: (EntryDraft) -> EntryDraft) = _state.update { it.copy(draft = change(it.draft), error = null) }

    private fun load() {
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            val id = args.entryId
            if (id == null) loadNew() else loadExisting(id)
        }
    }

    // Neuer Termin: alle Mitglieder sind vorausgewählt.
    private suspend fun loadNew() {
        when (val result = directory.members()) {
            is ApiResult.Success ->
                _state.update {
                    val schedule = it.draft.schedule.copy(participantIds = result.data.map { member -> member.first })
                    it.copy(isLoading = false, members = result.data, draft = it.draft.copy(schedule = schedule))
                }
            is ApiResult.Failure -> failLoad(result.error)
        }
    }

    private suspend fun loadExisting(id: String) {
        when (val result = loadEntry(id)) {
            is ApiResult.Success -> {
                val detail = result.data
                // Ohne Verbindung oder Mitgliederliste lässt sich nicht speichern.
                if (detail.isOffline || detail.members.isEmpty()) return failLoad(AppError.Network)
                _state.update { it.copy(isLoading = false, members = detail.members, draft = EntryDraft.of(detail.entry)) }
            }
            is ApiResult.Failure -> failLoad(result.error)
        }
    }

    private fun failLoad(error: AppError) = _state.update { it.copy(isLoading = false, loadError = error) }

    private fun save() {
        val current = _state.value
        if (!current.canSave) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            when (val result = saveEntry(current.draft)) {
                is ApiResult.Success -> _state.update { it.copy(isSaving = false, isSaved = true) }
                is ApiResult.Failure -> _state.update { it.copy(isSaving = false, error = result.error) }
            }
        }
    }
}
