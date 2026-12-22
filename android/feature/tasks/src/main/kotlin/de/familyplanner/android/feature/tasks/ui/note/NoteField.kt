package de.familyplanner.android.feature.tasks.ui.note

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.familyplanner.android.feature.tasks.domain.board.TaskLimits
import de.familyplanner.android.feature.tasks.domain.board.limitNoteInput

private const val NOTE_MAX_LINES = 4

/** Notizfeld mit Zeichenzähler; zählt wie der Server (UTF-16) und nimmt nie mehr als erlaubt an (REQ-TASK-029). */
@Composable
fun NoteField(
    note: String,
    onNoteChange: (String) -> Unit,
    label: String,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = note,
        onValueChange = { onNoteChange(limitNoteInput(it)) },
        label = { Text(label) },
        enabled = enabled,
        maxLines = NOTE_MAX_LINES,
        supportingText = { Text("${note.length}/${TaskLimits.NOTE_MAX}") },
        modifier = Modifier.fillMaxWidth(),
    )
}
