package de.familyplanner.android.feature.leisure.ui.diary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntryDetail
import de.familyplanner.android.feature.leisure.ui.ideaLabel
import de.familyplanner.android.feature.leisure.ui.memberName
import de.familyplanner.android.feature.leisure.ui.memberNames
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun DiaryEntryScreenRoute(
    args: DiaryEntryArgs,
    onRepeat: (ideaId: String) -> Unit,
    onDone: () -> Unit,
    viewModel: DiaryEntryViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(DiaryEntryEvent.Refresh) }
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onDone() }
    DiaryEntryScreen(state, viewModel::onEvent, onDone, onRepeat)
}

/** Ein Tagebucheintrag mit Bewertungen (REQ-LEIS-021, REQ-LEIS-023). */
@Composable
fun DiaryEntryScreen(
    state: DiaryEntryUiState,
    onEvent: (DiaryEntryEvent) -> Unit,
    onBack: () -> Unit,
    onRepeat: (ideaId: String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.leisure_back)) }
        val detail = state.detail
        when {
            detail != null -> EntryContent(detail, state, onEvent, onRepeat)
            state.isLoading -> CircularProgressIndicator()
            state.error == AppError.NotFound -> Text(stringResource(R.string.leisure_diary_gone))
            else -> {
                ErrorText(state.error)
                OutlinedButton(onClick = { onEvent(DiaryEntryEvent.Refresh) }) {
                    Text(stringResource(R.string.leisure_retry))
                }
            }
        }
    }
    if (state.isConfirmingDelete) {
        ConfirmDialog(
            title = stringResource(R.string.leisure_diary_delete_title),
            text = stringResource(R.string.leisure_diary_delete_text),
            confirmLabel = stringResource(R.string.leisure_delete),
            onConfirm = { onEvent(DiaryEntryEvent.ConfirmDelete) },
            onDismiss = { onEvent(DiaryEntryEvent.DismissDialog) },
        )
    }
}

@Composable
private fun EntryContent(
    detail: DiaryEntryDetail,
    state: DiaryEntryUiState,
    onEvent: (DiaryEntryEvent) -> Unit,
    onRepeat: (ideaId: String) -> Unit,
) {
    val entry = detail.entry
    Text(ideaLabel(entry.emoji, entry.title), style = MaterialTheme.typography.headlineSmall)
    Text(formatSchedule(entry.schedule))
    Text(stringResource(R.string.leisure_participants, memberNames(entry.participantIds, detail.names)))
    Ratings(detail)
    ErrorText(state.error)
    RatingPicker(state, onEvent)
    entry.ideaId?.let { ideaId ->
        OutlinedButton(onClick = { onRepeat(ideaId) }) { Text(stringResource(R.string.leisure_diary_repeat)) }
    }
    if (state.isParent) {
        TextButton(onClick = { onEvent(DiaryEntryEvent.AskDelete) }, enabled = !state.isBusy) {
            Text(stringResource(R.string.leisure_diary_delete))
        }
    }
}

@Composable
private fun Ratings(detail: DiaryEntryDetail) {
    Text(stringResource(R.string.leisure_diary_ratings), style = MaterialTheme.typography.titleMedium)
    if (detail.entry.ratings.isEmpty()) Text(stringResource(R.string.leisure_diary_unrated))
    detail.entry.ratings.forEach { rating ->
        val comment = rating.comment?.let { ": $it" }.orEmpty()
        Text("${rating.mood.emoji()} ${memberName(rating.memberId, detail.names)}$comment")
    }
}
