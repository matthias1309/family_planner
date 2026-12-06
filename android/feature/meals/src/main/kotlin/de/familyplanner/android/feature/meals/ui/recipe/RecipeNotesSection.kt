package de.familyplanner.android.feature.meals.ui.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.feature.meals.R
import de.familyplanner.android.feature.meals.domain.recipe.RecipeLimits
import de.familyplanner.android.feature.meals.domain.recipe.RecipeNote
import java.time.format.DateTimeFormatter
import java.util.Locale

private val NoteDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY)

/** Notizbereich der Rezept- und Kochansicht (REQ-MEAL-064–068); Rechte nur zur Anzeige, der Server prüft sie nochmals. */
@Composable
fun RecipeNotesSection(
    state: RecipeUiState,
    onEvent: (RecipeEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.recipe_notes), style = MaterialTheme.typography.titleSmall)
        if (state.notes.isEmpty()) {
            Text(stringResource(R.string.recipe_notes_empty), style = MaterialTheme.typography.bodyMedium)
        } else {
            state.notes.forEachIndexed { index, note ->
                if (index > 0) HorizontalDivider()
                NoteItem(note, state, onEvent)
            }
        }
        val draft = state.noteDraft
        if (draft != null) {
            NoteEditor(draft, state, onEvent)
        } else if (state.ownNote == null) {
            OutlinedButton(onClick = { onEvent(RecipeEvent.StartNote) }) { Text(stringResource(R.string.recipe_note_write)) }
        }
        ErrorText(state.noteError)
    }
}

@Composable
private fun authorLabel(
    memberId: String,
    state: RecipeUiState,
): String =
    when {
        memberId == state.ownMemberId -> stringResource(R.string.recipe_note_author_self)
        else -> state.memberNames[memberId] ?: stringResource(R.string.recipe_note_author_unknown)
    }

@Composable
private fun NoteItem(
    note: RecipeNote,
    state: RecipeUiState,
    onEvent: (RecipeEvent) -> Unit,
) {
    val author = authorLabel(note.memberId, state)
    val date = NoteDateFormat.format(note.updatedAt.atZone(BerlinZone))
    val isOwn = note.memberId == state.ownMemberId
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.recipe_note_header, author, date), style = MaterialTheme.typography.bodySmall)
        Text(note.text, style = MaterialTheme.typography.bodyMedium)
        if (state.canDeleteNote(note.memberId)) {
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                if (isOwn && state.noteDraft == null) {
                    val editDescription =
                        stringResource(
                            if (isOwn) R.string.recipe_note_edit_own_description else R.string.recipe_note_edit_description,
                            author,
                        )
                    TextButton(
                        onClick = { onEvent(RecipeEvent.StartNote) },
                        modifier = Modifier.semantics { contentDescription = editDescription },
                    ) { Text(stringResource(R.string.recipe_note_edit)) }
                }
                val deleteDescription =
                    stringResource(
                        if (isOwn) R.string.recipe_note_delete_own_description else R.string.recipe_note_delete_description,
                        author,
                    )
                TextButton(
                    onClick = { onEvent(RecipeEvent.RequestDeleteNote(note.memberId)) },
                    enabled = !state.isSavingNote,
                    modifier = Modifier.semantics { contentDescription = deleteDescription },
                ) { Text(stringResource(R.string.recipe_note_delete)) }
            }
        }
    }
}

@Composable
private fun NoteEditor(
    draft: String,
    state: RecipeUiState,
    onEvent: (RecipeEvent) -> Unit,
) {
    OutlinedTextField(
        value = draft,
        onValueChange = { onEvent(RecipeEvent.NoteChanged(it)) },
        label = { Text(stringResource(R.string.recipe_note_label)) },
        supportingText = { Text(stringResource(R.string.recipe_note_counter, draft.length, RecipeLimits.NOTE_MAX)) },
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onEvent(RecipeEvent.SaveNote) }, enabled = !state.isSavingNote) {
            Text(stringResource(R.string.recipe_note_save))
        }
        TextButton(onClick = { onEvent(RecipeEvent.CancelNote) }) { Text(stringResource(R.string.recipe_note_cancel)) }
    }
}
