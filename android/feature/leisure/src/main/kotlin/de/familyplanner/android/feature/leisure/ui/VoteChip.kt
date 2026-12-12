package de.familyplanner.android.feature.leisure.ui

import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.familyplanner.android.feature.leisure.R

/** 👍-Knopf mit Anzahl; markiert, wenn die eigene Stimme dabei ist (REQ-LEIS-005). */
@Composable
fun VoteChip(
    count: Int,
    hasVoted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val action = stringResource(if (hasVoted) R.string.leisure_vote_withdraw else R.string.leisure_vote_give)
    // Die Beschreibung ersetzt beim Vorlesen den sichtbaren Text, muss die Anzahl also selbst nennen.
    val description = stringResource(R.string.leisure_vote_description, count, action)
    FilterChip(
        selected = hasVoted,
        enabled = enabled,
        onClick = onClick,
        label = { Text(stringResource(R.string.leisure_votes, count)) },
        modifier = Modifier.semantics { contentDescription = description },
    )
}
