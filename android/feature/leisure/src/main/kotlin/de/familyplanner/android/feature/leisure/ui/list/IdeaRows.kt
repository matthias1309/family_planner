package de.familyplanner.android.feature.leisure.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.schedule.formatSchedule
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.hasVoted
import de.familyplanner.android.feature.leisure.ui.VoteChip
import de.familyplanner.android.feature.leisure.ui.ideaLabel
import de.familyplanner.android.feature.leisure.ui.memberName
import de.familyplanner.android.feature.leisure.ui.memberNames

private val RowPadding = 8.dp

private fun Modifier.openIdea(onClick: () -> Unit) = fillMaxWidth().clickable(onClick = onClick).padding(vertical = RowPadding)

@Composable
fun PendingIdeaRow(
    idea: Idea,
    names: Map<String, String>,
    isBusy: Boolean,
    onOpen: (String) -> Unit,
    onEvent: (IdeaListEvent) -> Unit,
) {
    Column(Modifier.openIdea { onOpen(idea.id) }) {
        Text(
            stringResource(R.string.leisure_pending_row, ideaLabel(idea.emoji, idea.title), memberName(idea.authorId, names)),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onEvent(IdeaListEvent.StartReject(idea)) }, enabled = !isBusy) {
                Text(stringResource(R.string.leisure_reject))
            }
            Button(onClick = { onEvent(IdeaListEvent.Approve(idea)) }, enabled = !isBusy) {
                Text(stringResource(R.string.leisure_approve))
            }
        }
    }
}

/** Zeile für „Meine Vorschläge“ und „Abgelehnt“: Titel und Status. */
@Composable
fun StatusIdeaRow(
    idea: Idea,
    onOpen: (String) -> Unit,
) {
    Column(Modifier.openIdea { onOpen(idea.id) }) {
        Text(ideaLabel(idea.emoji, idea.title))
        Text(statusText(idea), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun statusText(idea: Idea): String =
    if (idea.status == IdeaStatus.REJECTED) {
        stringResource(R.string.leisure_status_rejected, idea.rejectionReason ?: stringResource(R.string.leisure_no_reason))
    } else {
        stringResource(R.string.leisure_status_pending)
    }

@Composable
fun ApprovedIdeaRow(
    idea: Idea,
    names: Map<String, String>,
    memberId: String,
    isBusy: Boolean,
    onOpen: (String) -> Unit,
    onEvent: (IdeaListEvent) -> Unit,
    next: Activity? = null,
) {
    Column(Modifier.openIdea { onOpen(idea.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ideaLabel(idea.emoji, idea.title), modifier = Modifier.weight(1f))
            VoteChip(idea.voterIds.size, idea.hasVoted(memberId), !isBusy) { onEvent(IdeaListEvent.ToggleVote(idea)) }
        }
        next?.let {
            Text(stringResource(R.string.leisure_next_date, formatSchedule(it.schedule)), style = MaterialTheme.typography.bodySmall)
        }
        if (idea.voterIds.isNotEmpty()) {
            val voters = stringResource(R.string.leisure_voters, memberNames(idea.voterIds, names))
            Text(voters, style = MaterialTheme.typography.bodySmall)
        }
    }
}
