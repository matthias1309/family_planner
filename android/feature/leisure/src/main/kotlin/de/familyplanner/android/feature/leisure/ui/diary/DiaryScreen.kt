package de.familyplanner.android.feature.leisure.ui.diary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.core.ui.schedule.formatSchedule
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.diary.DiaryBoard
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntry
import de.familyplanner.android.feature.leisure.ui.ideaLabel
import org.koin.androidx.compose.koinViewModel

@Composable
fun DiaryRoute(
    onOpen: (String) -> Unit,
    viewModel: DiaryViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(DiaryEvent.Refresh) }
    DiaryScreen(state, viewModel::onEvent, onOpen)
}

/** Offene Termine (Eltern) und erlebte Aktivitäten, neueste zuerst (REQ-LEIS-020, REQ-LEIS-023). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(
    state: DiaryUiState,
    onEvent: (DiaryEvent) -> Unit,
    onOpen: (String) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = { onEvent(DiaryEvent.Refresh) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { ErrorText(state.error) }
            state.board?.let { board ->
                if (state.isParent) dueItems(board, state.isBusy, onEvent)
                entryItems(board, state.isParent, onOpen)
            }
        }
    }
    state.completing?.let { draft ->
        CompleteActivityDialog(draft, state.board?.members.orEmpty(), state.isBusy, onEvent)
    }
}

private fun LazyListScope.dueItems(
    board: DiaryBoard,
    isBusy: Boolean,
    onEvent: (DiaryEvent) -> Unit,
) {
    if (board.dueError != null) {
        item(key = "due-failed") {
            Text(stringResource(R.string.leisure_diary_due_failed), color = MaterialTheme.colorScheme.error)
        }
    }
    if (board.due.isEmpty()) return
    item(key = "due-header") {
        Text(stringResource(R.string.leisure_diary_due), style = MaterialTheme.typography.titleMedium)
    }
    board.due.forEach { activity ->
        item(key = "due-${activity.id}") { DueRow(activity, isBusy) { onEvent(DiaryEvent.StartComplete(activity)) } }
    }
    item(key = "due-divider") { HorizontalDivider() }
}

private fun LazyListScope.entryItems(
    board: DiaryBoard,
    isParent: Boolean,
    onOpen: (String) -> Unit,
) {
    if (board.entries.isEmpty() && (!isParent || board.due.isEmpty())) {
        item(key = "empty") { Text(stringResource(R.string.leisure_diary_empty)) }
    }
    board.entries.forEach { entry ->
        item(key = "entry-${entry.id}") { EntryCard(entry) { onOpen(entry.id) } }
    }
}

@Composable
private fun DueRow(
    activity: Activity,
    isBusy: Boolean,
    onComplete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${ideaLabel(activity.ideaEmoji, activity.ideaTitle)} · ${formatSchedule(activity.schedule)}",
            modifier = Modifier.weight(1f),
        )
        Button(onClick = onComplete, enabled = !isBusy) { Text(stringResource(R.string.leisure_diary_complete)) }
    }
}

@Composable
private fun EntryCard(
    entry: DiaryEntry,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            val ratings = moodSummary(entry.ratings).ifEmpty { stringResource(R.string.leisure_diary_unrated) }
            Text(ideaLabel(entry.emoji, entry.title), style = MaterialTheme.typography.titleMedium)
            Text("${formatSchedule(entry.schedule)} · $ratings")
        }
    }
}
