package de.familyplanner.android.feature.leisure.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.core.ui.components.SubmitButton
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.IdeaSetting
import de.familyplanner.android.feature.leisure.domain.LeisureLimits
import de.familyplanner.android.feature.leisure.ui.labelRes
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun IdeaEditScreenRoute(
    args: IdeaEditArgs,
    onDone: () -> Unit,
) {
    val viewModel = koinViewModel<IdeaEditViewModel> { parametersOf(args) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSaved) { if (state.isSaved) onDone() }
    IdeaEditScreen(state, viewModel::onEvent, onDone)
}

@Composable
fun IdeaEditScreen(
    state: IdeaEditUiState,
    onEvent: (IdeaEditEvent) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.leisure_back)) }
        Text(
            stringResource(if (state.isNew) R.string.leisure_edit_new else R.string.leisure_edit_existing),
            style = MaterialTheme.typography.headlineMedium,
        )
        if (state.isChild && state.isNew) Text(stringResource(R.string.leisure_hint_child_new))
        if (state.isChild && state.wasRejected) Text(stringResource(R.string.leisure_hint_child_rejected))
        ErrorText(state.loadError)
        if (state.loadError != null) {
            TextButton(onClick = { onEvent(IdeaEditEvent.Retry) }) { Text(stringResource(R.string.leisure_retry)) }
        }
        TextFields(state, onEvent)
        Attributes(state, onEvent)
        ErrorText(state.error)
        SubmitButton(
            text = stringResource(R.string.leisure_save),
            enabled = state.canSave,
            loading = state.isSaving,
            onClick = { onEvent(IdeaEditEvent.Save) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TextFields(
    state: IdeaEditUiState,
    onEvent: (IdeaEditEvent) -> Unit,
) {
    val draft = state.draft
    OutlinedTextField(
        value = draft.emoji,
        enabled = state.isEditable,
        onValueChange = { onEvent(IdeaEditEvent.EmojiChanged(it)) },
        label = { Text(stringResource(R.string.leisure_field_emoji)) },
        placeholder = { Text(stringResource(R.string.leisure_field_emoji_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    val enabled = state.isEditable
    CountedField(R.string.leisure_field_title, draft.title, LeisureLimits.TITLE_MAX, enabled) {
        onEvent(IdeaEditEvent.TitleChanged(it))
    }
    CountedField(R.string.leisure_field_note, draft.note, LeisureLimits.NOTE_MAX, enabled, singleLine = false) {
        onEvent(IdeaEditEvent.NoteChanged(it))
    }
    CountedField(R.string.leisure_field_link, draft.link, LeisureLimits.LINK_MAX, enabled, KeyboardType.Uri) {
        onEvent(IdeaEditEvent.LinkChanged(it))
    }
}

@Composable
private fun CountedField(
    labelRes: Int,
    value: String,
    max: Int,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        label = { Text(stringResource(labelRes)) },
        supportingText = { Text(stringResource(R.string.leisure_counter, value.length, max)) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = singleLine,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Attributes(
    state: IdeaEditUiState,
    onEvent: (IdeaEditEvent) -> Unit,
) {
    ChoiceRow(
        R.string.leisure_field_setting,
        IdeaSetting.entries,
        state.draft.setting,
        state.isEditable,
        { stringResource(it.labelRes()) },
    ) {
        onEvent(IdeaEditEvent.SettingChanged(it))
    }
    ChoiceRow(R.string.leisure_field_cost, IdeaCost.entries, state.draft.cost, state.isEditable, { stringResource(it.labelRes()) }) {
        onEvent(IdeaEditEvent.CostChanged(it))
    }
    ChoiceRow(R.string.leisure_field_duration, IdeaDuration.entries, state.draft.duration, state.isEditable, {
        stringResource(it.labelRes())
    }) {
        onEvent(IdeaEditEvent.DurationChanged(it))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(
    titleRes: Int,
    options: List<T>,
    selected: T?,
    enabled: Boolean,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                FilterChip(
                    selected = selected == option,
                    enabled = enabled,
                    onClick = { onSelect(option) },
                    label = { Text(label(option)) },
                )
            }
        }
    }
}
