package de.familyplanner.android.feature.leisure.ui.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.ui.ideaLabel
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ActivityEditScreenRoute(
    args: ActivityEditArgs,
    onDone: () -> Unit,
) {
    val viewModel = koinViewModel<ActivityEditViewModel> { parametersOf(args) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSaved) { if (state.isSaved) onDone() }
    ActivityEditScreen(state, viewModel::onEvent, onDone)
}

@Composable
fun ActivityEditScreen(
    state: ActivityEditUiState,
    onEvent: (ActivityEditEvent) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.leisure_back)) }
        if (state.isLoading) CircularProgressIndicator()
        state.idea?.let {
            val titleRes = if (state.isNew) R.string.leisure_plan_title else R.string.leisure_reschedule_title
            Text(stringResource(titleRes, ideaLabel(it.emoji, it.title)), style = MaterialTheme.typography.headlineSmall)
        }
        ErrorText(state.loadError)
        if (state.loadError != null) {
            TextButton(onClick = { onEvent(ActivityEditEvent.Retry) }) { Text(stringResource(R.string.leisure_retry)) }
        }
        if (!state.isEditable) return@Column
        ScheduleFields(state.draft, state.members, { onEvent(ActivityEditEvent.ScheduleChanged(it)) })
        ErrorText(state.error)
        SubmitButton(
            text = stringResource(if (state.isNew) R.string.leisure_plan else R.string.leisure_reschedule),
            enabled = state.canSave,
            loading = state.isSaving,
            onClick = { onEvent(ActivityEditEvent.Save) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
