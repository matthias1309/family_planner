package de.familyplanner.android.feature.tasks.ui.note

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import de.familyplanner.android.feature.tasks.R
import de.familyplanner.android.feature.tasks.domain.board.normalizedNote

/** Notiz an der Karte ergänzen, ändern oder entfernen; [onConfirm] mit `null` entfernt sie (REQ-TASK-029). */
@Composable
fun NoteDialog(
    title: String,
    initial: String?,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by rememberSaveable { mutableStateOf(initial.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tasks_note_title, title)) },
        text = { NoteField(note, { note = it }, stringResource(R.string.tasks_note_label)) },
        confirmButton = {
            TextButton(onClick = { onConfirm(normalizedNote(note)) }, enabled = normalizedNote(note) != initial) {
                Text(stringResource(R.string.tasks_save))
            }
        },
        dismissButton = {
            if (initial != null) TextButton(onClick = { onConfirm(null) }) { Text(stringResource(R.string.tasks_note_remove)) }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tasks_cancel)) }
        },
    )
}
