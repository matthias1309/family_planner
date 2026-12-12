package de.familyplanner.android.feature.leisure.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.ui.RejectIdeaDialog
import org.koin.androidx.compose.koinViewModel

@Composable
fun IdeaListRoute(
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    viewModel: IdeaListViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(IdeaListEvent.Refresh) }
    IdeaListScreen(state, viewModel::onEvent, onOpen, onCreate)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeaListScreen(
    state: IdeaListUiState,
    onEvent: (IdeaListEvent) -> Unit,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = { onEvent(IdeaListEvent.Refresh) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text(stringResource(R.string.leisure_title), style = MaterialTheme.typography.headlineMedium) }
            item {
                Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.leisure_suggest)) }
            }
            item { ErrorText(state.error) }
            if (state.isStale) {
                item { Text(stringResource(R.string.leisure_review_stale), color = MaterialTheme.colorScheme.error) }
            }
            ideaItems(state, onEvent, onOpen)
        }
    }
    state.rejecting?.let { rejection ->
        RejectIdeaDialog(
            rejection = rejection,
            isBusy = state.isBusy,
            onReasonChange = { onEvent(IdeaListEvent.RejectReasonChanged(it)) },
            onConfirm = { onEvent(IdeaListEvent.ConfirmReject) },
            onDismiss = { onEvent(IdeaListEvent.DismissDialog) },
        )
    }
}

private fun LazyListScope.ideaItems(
    state: IdeaListUiState,
    onEvent: (IdeaListEvent) -> Unit,
    onOpen: (String) -> Unit,
) {
    val board = state.board ?: return
    val sections = state.sections ?: return
    section("pending", R.string.leisure_section_pending, sections.pending) {
        PendingIdeaRow(it, board.names, state.isBusy, onOpen, onEvent)
    }
    section("mine", R.string.leisure_section_mine, sections.mine) { StatusIdeaRow(it, onOpen) }
    item(key = "filter") { IdeaFilterRows(state.filter) { onEvent(IdeaListEvent.SetFilter(it)) } }
    if (sections.approved.isEmpty()) {
        val hasApproved = board.ideas.any { it.status == IdeaStatus.APPROVED }
        val emptyText = if (hasApproved) R.string.leisure_empty_filtered else R.string.leisure_empty
        item(key = "empty") { Text(stringResource(emptyText)) }
    }
    sections.approved.forEach { idea ->
        item(key = "idea-${idea.id}") {
            ApprovedIdeaRow(idea, board.names, state.memberId, state.isBusy, onOpen, onEvent)
        }
    }
    section("rejected", R.string.leisure_section_rejected, sections.rejected) { StatusIdeaRow(it, onOpen) }
}

private fun LazyListScope.section(
    key: String,
    titleRes: Int,
    ideas: List<Idea>,
    row: @Composable (Idea) -> Unit,
) {
    if (ideas.isEmpty()) return
    item(key = "header-$key") { Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium) }
    ideas.forEach { idea -> item(key = "$key-${idea.id}") { row(idea) } }
}
