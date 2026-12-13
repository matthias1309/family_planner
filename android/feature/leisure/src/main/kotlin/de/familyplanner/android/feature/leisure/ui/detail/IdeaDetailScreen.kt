package de.familyplanner.android.feature.leisure.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.ui.components.ConfirmDialog
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaDetail
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.canDelete
import de.familyplanner.android.feature.leisure.domain.canEdit
import de.familyplanner.android.feature.leisure.domain.canReview
import de.familyplanner.android.feature.leisure.domain.canVote
import de.familyplanner.android.feature.leisure.domain.hasVoted
import de.familyplanner.android.feature.leisure.ui.RejectIdeaDialog
import de.familyplanner.android.feature.leisure.ui.VoteChip
import de.familyplanner.android.feature.leisure.ui.ideaLabel
import de.familyplanner.android.feature.leisure.ui.labelRes
import de.familyplanner.android.feature.leisure.ui.list.statusText
import de.familyplanner.android.feature.leisure.ui.memberName
import de.familyplanner.android.feature.leisure.ui.memberNames
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun IdeaDetailScreenRoute(
    args: IdeaDetailArgs,
    onEdit: (String) -> Unit,
    onPlan: (String?) -> Unit,
    onDone: () -> Unit,
) {
    val viewModel = koinViewModel<IdeaDetailViewModel> { parametersOf(args) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(IdeaDetailEvent.Refresh) }
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onDone() }
    IdeaDetailScreen(state, viewModel::onEvent, onEdit, onDone, onPlan)
}

@Composable
fun IdeaDetailScreen(
    state: IdeaDetailUiState,
    onEvent: (IdeaDetailEvent) -> Unit,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
    onPlan: (activityId: String?) -> Unit = {},
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.leisure_back)) }
        if (state.isLoading && state.detail == null) CircularProgressIndicator()
        ErrorText(state.error)
        if (state.error != null && state.detail == null) {
            TextButton(onClick = { onEvent(IdeaDetailEvent.Refresh) }) { Text(stringResource(R.string.leisure_retry)) }
        }
        if (state.isStale) Text(stringResource(R.string.leisure_review_stale), color = MaterialTheme.colorScheme.error)
        state.detail?.let {
            IdeaInfo(it)
            ActivitySection(it, state, onEvent, onPlan)
            IdeaButtons(it.idea, state, onEvent, onEdit)
        }
    }
    DetailDialogs(state, onEvent)
}

@Composable
private fun IdeaInfo(detail: IdeaDetail) {
    val idea = detail.idea
    Text(ideaLabel(idea.emoji, idea.title), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.leisure_author, memberName(idea.authorId, detail.names)))
    if (idea.status != IdeaStatus.APPROVED) Text(statusText(idea))
    val attributes =
        listOfNotNull(idea.setting?.labelRes(), idea.cost?.labelRes(), idea.duration?.labelRes()).map { stringResource(it) }
    if (attributes.isNotEmpty()) Text(attributes.joinToString(" · "))
    idea.note?.let { Text(it) }
    idea.link?.let { IdeaLink(it) }
    if (idea.voterIds.isNotEmpty()) {
        Text(stringResource(R.string.leisure_voters, memberNames(idea.voterIds, detail.names)))
    }
}

@Composable
private fun IdeaLink(link: String) {
    val uriHandler = LocalUriHandler.current
    var hasFailed by remember(link) { mutableStateOf(false) }
    // Ohne passende App wirft openUri; dann nur eine Meldung zeigen.
    TextButton(onClick = { hasFailed = runCatching { uriHandler.openUri(link) }.isFailure }) {
        Text(stringResource(R.string.leisure_link))
    }
    if (hasFailed) Text(stringResource(R.string.leisure_link_failed), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun IdeaButtons(
    idea: Idea,
    state: IdeaDetailUiState,
    onEvent: (IdeaDetailEvent) -> Unit,
    onEdit: (String) -> Unit,
) {
    val isEnabled = !state.isBusy
    if (idea.canVote()) {
        VoteChip(idea.voterIds.size, idea.hasVoted(state.memberId), isEnabled) { onEvent(IdeaDetailEvent.ToggleVote) }
    }
    if (idea.canReview(state.isParent)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { onEvent(IdeaDetailEvent.StartReject) }, enabled = isEnabled) {
                Text(stringResource(R.string.leisure_reject))
            }
            Button(onClick = { onEvent(IdeaDetailEvent.Approve) }, enabled = isEnabled) {
                Text(stringResource(R.string.leisure_approve))
            }
        }
    }
    if (idea.canEdit(state.memberId, state.isParent)) {
        Button(onClick = { onEdit(idea.id) }, enabled = isEnabled) { Text(stringResource(R.string.leisure_edit)) }
    } else if (idea.authorId == state.memberId) {
        Text(stringResource(R.string.leisure_approved_locked), style = MaterialTheme.typography.bodySmall)
    }
    if (idea.canDelete(state.memberId, state.isParent)) {
        OutlinedButton(onClick = { onEvent(IdeaDetailEvent.AskDelete) }, enabled = isEnabled) {
            Text(stringResource(R.string.leisure_delete))
        }
    }
}

@Composable
private fun DetailDialogs(
    state: IdeaDetailUiState,
    onEvent: (IdeaDetailEvent) -> Unit,
) {
    state.rejecting?.let { rejection ->
        RejectIdeaDialog(
            rejection = rejection,
            isBusy = state.isBusy,
            onReasonChange = { onEvent(IdeaDetailEvent.RejectReasonChanged(it)) },
            onConfirm = { onEvent(IdeaDetailEvent.ConfirmReject) },
            onDismiss = { onEvent(IdeaDetailEvent.DismissDialog) },
        )
    }
    val idea = state.detail?.idea
    state.cancelling?.let { CancelActivityDialog(it, onEvent) }
    if (state.isConfirmingDelete && idea != null) {
        ConfirmDialog(
            title = stringResource(R.string.leisure_delete_title, ideaLabel(idea.emoji, idea.title)),
            text = stringResource(R.string.leisure_delete_text),
            confirmLabel = stringResource(R.string.leisure_delete),
            onConfirm = { onEvent(IdeaDetailEvent.ConfirmDelete) },
            onDismiss = { onEvent(IdeaDetailEvent.DismissDialog) },
        )
    }
}
