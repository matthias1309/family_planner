package de.familyplanner.android.feature.calendar.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.ui.schedule.formatScheduleTime
import de.familyplanner.android.core.ui.schedule.formatShortWeekday
import de.familyplanner.android.feature.calendar.R
import org.koin.androidx.compose.koinViewModel

@Composable
fun TodayNextRoute(onOpen: () -> Unit) {
    val viewModel = koinViewModel<TodayNextViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    TodayNextCard(state, onOpen)
}

/** Karte „Als Nächstes“; ohne eigenen Termin wird nichts gezeichnet. */
@Composable
fun TodayNextCard(
    state: TodayNextUiState,
    onOpen: () -> Unit,
) {
    val entry = state.entry ?: return
    val start = entry.schedule.startDate
    val day =
        when {
            !start.isAfter(state.today) -> stringResource(R.string.calendar_today)
            start == state.today.plusDays(1) -> stringResource(R.string.calendar_tomorrow)
            else -> formatShortWeekday(start)
        }
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.calendar_next_title), style = MaterialTheme.typography.titleMedium)
            val label = "${entry.emoji} ${entry.title}"
            Text(stringResource(R.string.calendar_next_line, day, label, formatScheduleTime(entry.schedule)))
        }
    }
}
