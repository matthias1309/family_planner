package de.familyplanner.android.feature.leisure.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.components.ConfirmDialog
import de.familyplanner.android.core.ui.schedule.formatDayHeader
import de.familyplanner.android.core.ui.schedule.formatSchedule
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.IdeaDetail
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.ui.ideaLabel
import de.familyplanner.android.feature.leisure.ui.memberNames

/** Kommende Termine der Idee; Eltern planen ein, verschieben und sagen ab (REQ-LEIS-010, REQ-LEIS-011). */
@Composable
fun ActivitySection(
    detail: IdeaDetail,
    state: IdeaDetailUiState,
    onEvent: (IdeaDetailEvent) -> Unit,
    onPlan: (activityId: String?) -> Unit,
) {
    if (detail.activities.isNotEmpty()) {
        Text(stringResource(R.string.leisure_dates), style = MaterialTheme.typography.titleMedium)
    }
    detail.activities.forEach { activity ->
        val completed = if (activity.isCompleted) " · ${stringResource(R.string.leisure_activity_completed)}" else ""
        Text("${formatSchedule(activity.schedule)} · ${participants(activity, detail.names)}$completed")
        // Erledigte Termine lehnt der Server für Verschieben und Absagen ab (REQ-LEIS-020).
        if (state.isParent && !activity.isCompleted) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onPlan(activity.id) }, enabled = !state.isBusy) {
                    Text(stringResource(R.string.leisure_reschedule))
                }
                OutlinedButton(onClick = { onEvent(IdeaDetailEvent.AskCancel(activity)) }, enabled = !state.isBusy) {
                    Text(stringResource(R.string.leisure_cancel_activity))
                }
            }
        }
    }
    if (detail.activitiesError != null) {
        Text(stringResource(R.string.leisure_dates_failed), color = MaterialTheme.colorScheme.error)
    }
    // Ohne aktuellen Stand könnte derselbe Termin doppelt eingeplant werden.
    if (state.isParent && detail.idea.status == IdeaStatus.APPROVED && detail.activitiesError == null) {
        Button(onClick = { onPlan(null) }, enabled = !state.isBusy) { Text(stringResource(R.string.leisure_plan)) }
    }
}

@Composable
private fun participants(
    activity: Activity,
    names: Map<String, String>,
): String {
    val isEveryone = names.isNotEmpty() && activity.participantIds.containsAll(names.keys)
    val who = if (isEveryone) stringResource(R.string.leisure_everyone) else memberNames(activity.participantIds, names)
    return stringResource(R.string.leisure_participants, who)
}

@Composable
fun CancelActivityDialog(
    activity: Activity,
    onEvent: (IdeaDetailEvent) -> Unit,
) {
    ConfirmDialog(
        title =
            stringResource(
                R.string.leisure_cancel_activity_title,
                ideaLabel(activity.ideaEmoji, activity.ideaTitle),
                formatDayHeader(activity.schedule.startDate),
            ),
        text = stringResource(R.string.leisure_cancel_activity_text),
        confirmLabel = stringResource(R.string.leisure_cancel_activity),
        onConfirm = { onEvent(IdeaDetailEvent.ConfirmCancel) },
        onDismiss = { onEvent(IdeaDetailEvent.DismissDialog) },
    )
}
