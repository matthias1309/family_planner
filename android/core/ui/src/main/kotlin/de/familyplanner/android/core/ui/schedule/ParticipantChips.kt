package de.familyplanner.android.core.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.R

/** Auswahl der Teilnehmenden; [members] sind (memberId, Name), [onChange] liefert die IDs in dieser Reihenfolge. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParticipantChips(
    selectedIds: List<String>,
    members: List<Pair<String, String>>,
    onChange: (List<String>) -> Unit,
    enabled: Boolean = true,
    label: String = stringResource(R.string.schedule_participants),
) {
    val memberIds = members.map { it.first }
    Text(label, style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        members.forEach { (id, name) ->
            val selected = id in selectedIds
            FilterChip(
                selected = selected,
                enabled = enabled,
                onClick = {
                    val ids = if (selected) selectedIds - id else selectedIds + id
                    onChange(memberIds.filter { it in ids })
                },
                label = { Text(name) },
            )
        }
        // Ohne Mitgliederliste würde „Alle“ die Auswahl leeren.
        TextButton(onClick = { onChange(memberIds) }, enabled = enabled && memberIds.isNotEmpty()) {
            Text(stringResource(R.string.schedule_all))
        }
    }
}
