package de.familyplanner.android.feature.calendar.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.components.ConfirmDialog
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.core.ui.schedule.formatSchedule
import de.familyplanner.android.feature.calendar.R
import de.familyplanner.android.feature.calendar.domain.EntryDetail
import de.familyplanner.android.feature.calendar.ui.list.participantsLabel
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun EntryDetailScreenRoute(
    args: EntryDetailArgs,
    onEdit: (String) -> Unit,
    onDone: () -> Unit,
) {
    val viewModel = koinViewModel<EntryDetailViewModel> { parametersOf(args) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(EntryDetailEvent.Refresh) }
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onDone() }
    EntryDetailScreen(state, viewModel::onEvent, onEdit, onDone)
}

@Composable
fun EntryDetailScreen(
    state: EntryDetailUiState,
    onEvent: (EntryDetailEvent) -> Unit,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.calendar_back)) }
        if (state.isLoading && state.detail == null) CircularProgressIndicator()
        if (state.error == AppError.NotFound) Text(stringResource(R.string.calendar_gone)) else ErrorText(state.error)
        if (state.error != null && state.detail == null) {
            TextButton(onClick = { onEvent(EntryDetailEvent.Refresh) }) { Text(stringResource(R.string.calendar_retry)) }
        }
        val detail = state.detail ?: return@Column
        EntryInfo(detail)
        if (!detail.entry.isFree) Text(stringResource(R.string.calendar_source_hint))
        if (state.canEdit) {
            Button(onClick = { onEdit(detail.entry.id) }, enabled = !state.isBusy) { Text(stringResource(R.string.calendar_edit)) }
            OutlinedButton(onClick = { onEvent(EntryDetailEvent.AskDelete) }, enabled = !state.isBusy) {
                Text(stringResource(R.string.calendar_delete))
            }
        }
    }
    val entry = state.detail?.entry
    if (state.isConfirmingDelete && entry != null) {
        ConfirmDialog(
            title = stringResource(R.string.calendar_delete_title, "${entry.emoji} ${entry.title}"),
            text = stringResource(R.string.calendar_delete_text),
            confirmLabel = stringResource(R.string.calendar_delete),
            onConfirm = { onEvent(EntryDetailEvent.ConfirmDelete) },
            onDismiss = { onEvent(EntryDetailEvent.DismissDialog) },
        )
    }
}

@Composable
private fun EntryInfo(detail: EntryDetail) {
    val entry = detail.entry
    Text("${entry.emoji} ${entry.title}", style = MaterialTheme.typography.headlineMedium)
    Text(formatSchedule(entry.schedule))
    Text(participantsLabel(entry.participantIds, detail.members))
    entry.note?.let { Text(it) }
}
