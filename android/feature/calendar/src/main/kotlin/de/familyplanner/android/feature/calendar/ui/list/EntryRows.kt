package de.familyplanner.android.feature.calendar.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.schedule.formatDayHeader
import de.familyplanner.android.core.ui.schedule.formatScheduleTime
import de.familyplanner.android.feature.calendar.R
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.Members

/** „Alle“, wenn alle Mitglieder teilnehmen, sonst die Namen. */
@Composable
fun participantsLabel(
    participantIds: List<String>,
    members: Members,
): String {
    if (members.isNotEmpty() && members.all { it.first in participantIds }) return stringResource(R.string.calendar_everyone)
    val names = members.toMap()
    val fallback = stringResource(R.string.calendar_someone)
    return participantIds.joinToString { names[it] ?: fallback }
}

/** „14:00“, „ganztägig · bis So. 20.12.“ */
@Composable
fun timeLabel(entry: CalendarEntry): String {
    val until = entry.schedule.endDate?.let { stringResource(R.string.calendar_until, formatDayHeader(it)) }
    return listOfNotNull(formatScheduleTime(entry.schedule), until).joinToString(" · ")
}

@Composable
fun EntryRow(
    entry: CalendarEntry,
    members: Members,
    onOpen: (CalendarEntry) -> Unit,
) {
    Column(Modifier.fillMaxWidth().clickable { onOpen(entry) }.padding(vertical = 8.dp)) {
        Text("${entry.emoji} ${entry.title}", style = MaterialTheme.typography.bodyLarge)
        Text(timeLabel(entry), style = MaterialTheme.typography.bodySmall)
        Text(participantsLabel(entry.participantIds, members), style = MaterialTheme.typography.bodySmall)
    }
}
