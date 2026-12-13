package de.familyplanner.android.feature.calendar.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.core.ui.formatDateTime
import de.familyplanner.android.core.ui.schedule.formatDayHeader
import de.familyplanner.android.feature.calendar.R
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.CalendarSnapshot
import de.familyplanner.android.feature.calendar.domain.entriesOn
import de.familyplanner.android.feature.calendar.domain.entryCounts
import de.familyplanner.android.feature.calendar.domain.groupByStartDay
import de.familyplanner.android.feature.calendar.domain.months

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onEvent: (CalendarEvent) -> Unit,
    onOpen: (CalendarEntry) -> Unit,
    onAdd: () -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = { onEvent(CalendarEvent.Refresh) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val snapshot = state.snapshot
            if (state.isOffline && snapshot != null) {
                item { Text(stringResource(R.string.calendar_offline, formatDateTime(snapshot.syncedAt))) }
            }
            item { ModeRow(state.mode) { onEvent(CalendarEvent.SetMode(it)) } }
            if (state.canAct) {
                item { Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.calendar_add)) } }
            }
            item { ErrorText(state.error) }
            if (snapshot == null) return@LazyColumn
            when (state.mode) {
                CalendarMode.LIST -> listItems(state, snapshot, onOpen)
                CalendarMode.MONTH -> monthItems(state, snapshot, onEvent, onOpen)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeRow(
    mode: CalendarMode,
    onSelect: (CalendarMode) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        CalendarMode.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == mode,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, CalendarMode.entries.size),
            ) {
                val label = if (option == CalendarMode.LIST) R.string.calendar_mode_list else R.string.calendar_mode_month
                Text(stringResource(label))
            }
        }
    }
}

private fun LazyListScope.listItems(
    state: CalendarUiState,
    snapshot: CalendarSnapshot,
    onOpen: (CalendarEntry) -> Unit,
) {
    val groups = groupByStartDay(snapshot.entries, state.today)
    if (groups.isEmpty()) item { Text(stringResource(R.string.calendar_empty)) }
    groups.forEach { (day, entries) ->
        item(key = "day-$day") { Text(formatDayHeader(day), style = MaterialTheme.typography.titleMedium) }
        entries.forEach { entry -> item(key = "entry-${entry.id}") { EntryRow(entry, state.members, onOpen) } }
    }
}

private fun LazyListScope.monthItems(
    state: CalendarUiState,
    snapshot: CalendarSnapshot,
    onEvent: (CalendarEvent) -> Unit,
    onOpen: (CalendarEntry) -> Unit,
) {
    item(key = "grid") {
        MonthGrid(state, months(snapshot.window, state.today), entryCounts(snapshot.entries, state.month), onEvent)
    }
    item(key = "selected") { Text(formatDayHeader(state.selectedDay), style = MaterialTheme.typography.titleMedium) }
    val entries = entriesOn(snapshot.entries, state.selectedDay)
    if (entries.isEmpty()) item { Text(stringResource(R.string.calendar_day_empty)) }
    entries.forEach { entry -> item(key = "entry-${entry.id}") { EntryRow(entry, state.members, onOpen) } }
}
