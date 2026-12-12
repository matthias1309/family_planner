package de.familyplanner.android.feature.leisure.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.LeisureLimits
import de.familyplanner.android.feature.leisure.domain.validateRejection

@Composable
fun RejectIdeaDialog(
    rejection: Rejection,
    isBusy: Boolean,
    onReasonChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.leisure_reject_title, ideaLabel(rejection.idea.emoji, rejection.idea.title)))
        },
        text = {
            Column {
                OutlinedTextField(
                    value = rejection.reason,
                    onValueChange = onReasonChange,
                    label = { Text(stringResource(R.string.leisure_reject_reason)) },
                    supportingText = {
                        Text(stringResource(R.string.leisure_counter, rejection.reason.length, LeisureLimits.REASON_MAX))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                ErrorText(rejection.error)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = validateRejection(rejection.reason) == null && !isBusy) {
                Text(stringResource(R.string.leisure_reject))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.leisure_cancel)) } },
    )
}
