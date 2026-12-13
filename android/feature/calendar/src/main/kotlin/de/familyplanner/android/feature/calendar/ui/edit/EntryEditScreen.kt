package de.familyplanner.android.feature.calendar.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.core.ui.components.SubmitButton
import de.familyplanner.android.core.ui.schedule.ScheduleFields
import de.familyplanner.android.feature.calendar.R
import de.familyplanner.android.feature.calendar.domain.CalendarLimits
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun EntryEditScreenRoute(
    args: EntryEditArgs,
    onDone: () -> Unit,
) {
    val viewModel = koinViewModel<EntryEditViewModel> { parametersOf(args) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSaved) { if (state.isSaved) onDone() }
    EntryEditScreen(state, viewModel::onEvent, onDone)
}

@Composable
fun EntryEditScreen(
    state: EntryEditUiState,
    onEvent: (EntryEditEvent) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.calendar_back)) }
        Text(
            stringResource(if (state.isNew) R.string.calendar_edit_new else R.string.calendar_edit_existing),
            style = MaterialTheme.typography.headlineMedium,
        )
        ErrorText(state.loadError)
        if (state.loadError != null) {
            TextButton(onClick = { onEvent(EntryEditEvent.Retry) }) { Text(stringResource(R.string.calendar_retry)) }
        }
        TextFields(state, onEvent)
        ScheduleFields(state.draft.schedule, state.members, { onEvent(EntryEditEvent.ScheduleChanged(it)) }, state.isEditable)
        ErrorText(state.error)
        SubmitButton(
            text = stringResource(R.string.calendar_save),
            enabled = state.canSave,
            loading = state.isSaving,
            onClick = { onEvent(EntryEditEvent.Save) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TextFields(
    state: EntryEditUiState,
    onEvent: (EntryEditEvent) -> Unit,
) {
    val draft = state.draft
    CountedField(R.string.calendar_field_title, draft.title, CalendarLimits.TITLE_MAX, state.isEditable) {
        onEvent(EntryEditEvent.TitleChanged(it))
    }
    OutlinedTextField(
        value = draft.emoji,
        enabled = state.isEditable,
        onValueChange = { onEvent(EntryEditEvent.EmojiChanged(it)) },
        label = { Text(stringResource(R.string.calendar_field_emoji)) },
        placeholder = { Text(stringResource(R.string.calendar_field_emoji_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    CountedField(R.string.calendar_field_note, draft.note, CalendarLimits.NOTE_MAX, state.isEditable, singleLine = false) {
        onEvent(EntryEditEvent.NoteChanged(it))
    }
}

@Composable
private fun CountedField(
    labelRes: Int,
    value: String,
    max: Int,
    enabled: Boolean,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        label = { Text(stringResource(labelRes)) },
        supportingText = { Text(stringResource(R.string.calendar_counter, value.length, max)) },
        singleLine = singleLine,
        modifier = Modifier.fillMaxWidth(),
    )
}
