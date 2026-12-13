package de.familyplanner.android.feature.leisure.ui.diary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.core.ui.schedule.ParticipantChips
import de.familyplanner.android.core.ui.schedule.formatSchedule
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.ui.ideaLabel

/** Teilnehmende bestätigen oder ändern (REQ-LEIS-020). */
@Composable
fun CompleteActivityDialog(
    draft: CompletionDraft,
    members: List<Pair<String, String>>,
    isBusy: Boolean,
    onEvent: (DiaryEvent) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onEvent(DiaryEvent.DismissDialog) },
        title = {
            val label = ideaLabel(draft.activity.ideaEmoji, draft.activity.ideaTitle)
            Text(stringResource(R.string.leisure_diary_complete_title, label))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatSchedule(draft.activity.schedule))
                ParticipantChips(
                    selectedIds = draft.participantIds,
                    members = members,
                    onChange = { onEvent(DiaryEvent.CompletionParticipantsChanged(it)) },
                    enabled = !isBusy,
                    label = stringResource(R.string.leisure_diary_who),
                )
                ErrorText(draft.error)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onEvent(DiaryEvent.ConfirmComplete) },
                enabled = draft.participantIds.isNotEmpty() && !isBusy,
            ) { Text(stringResource(R.string.leisure_diary_complete)) }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(DiaryEvent.DismissDialog) }, enabled = !isBusy) { Text(stringResource(R.string.leisure_cancel)) }
        },
    )
}
