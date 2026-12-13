package de.familyplanner.android.feature.leisure.ui.diary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.core.ui.components.SubmitButton
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.LeisureLimits
import de.familyplanner.android.feature.leisure.domain.diary.Mood

/** Eigene Bewertung: Stimmung und ein Satz (REQ-LEIS-021). */
@Composable
fun RatingPicker(
    state: DiaryEntryUiState,
    onEvent: (DiaryEntryEvent) -> Unit,
) {
    Text(stringResource(R.string.leisure_diary_own_rating), style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Mood.entries.forEach { mood ->
            val description = stringResource(mood.descriptionRes())
            FilterChip(
                selected = state.mood == mood,
                enabled = !state.isBusy,
                onClick = { onEvent(DiaryEntryEvent.MoodSelected(mood)) },
                label = { Text(mood.emoji()) },
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
    OutlinedTextField(
        value = state.comment,
        enabled = !state.isBusy,
        onValueChange = { onEvent(DiaryEntryEvent.CommentChanged(it)) },
        label = { Text(stringResource(R.string.leisure_diary_sentence)) },
        supportingText = {
            Text(stringResource(R.string.leisure_counter, state.comment.length, LeisureLimits.RATING_COMMENT_MAX))
        },
        modifier = Modifier.fillMaxWidth(),
    )
    ErrorText(state.ratingError)
    SubmitButton(
        text = stringResource(R.string.leisure_save),
        enabled = state.mood != null,
        loading = state.isBusy,
        onClick = { onEvent(DiaryEntryEvent.SaveRating) },
    )
}
