package de.familyplanner.android.core.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.familyplanner.android.core.ui.R

/** Datum, Uhrzeit und Teilnehmende eines Termins; [members] sind (memberId, Name) in Anzeigereihenfolge. */
@Composable
fun ScheduleFields(
    draft: ScheduleDraft,
    members: List<Pair<String, String>>,
    onChange: (ScheduleDraft) -> Unit,
    enabled: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DayFields(draft, onChange, enabled)
        TimeFields(draft, onChange, enabled)
        ParticipantChips(draft.participantIds, members, { onChange(draft.copy(participantIds = it)) }, enabled)
    }
}

@Composable
private fun DayFields(
    draft: ScheduleDraft,
    onChange: (ScheduleDraft) -> Unit,
    enabled: Boolean,
) {
    DateField(stringResource(R.string.schedule_date), draft.startDate, { onChange(draft.withStartDate(it)) }, enabled)
    SwitchRow(stringResource(R.string.schedule_several_days), draft.hasEndDate, enabled) { on ->
        val end = if (draft.endDate > draft.startDate) draft.endDate else draft.startDate.plusDays(1)
        onChange(draft.copy(hasEndDate = on, endDate = end))
    }
    if (draft.hasEndDate) {
        DateField(stringResource(R.string.schedule_end_date), draft.endDate, { onChange(draft.copy(endDate = it)) }, enabled)
    }
}

@Composable
private fun TimeFields(
    draft: ScheduleDraft,
    onChange: (ScheduleDraft) -> Unit,
    enabled: Boolean,
) {
    SwitchRow(stringResource(R.string.schedule_time), draft.hasStartTime, enabled) { on ->
        onChange(draft.copy(hasStartTime = on, hasEndTime = on && draft.hasEndTime))
    }
    if (!draft.hasStartTime) return
    TimeField(stringResource(R.string.schedule_start_time), draft.startTime, { onChange(draft.copy(startTime = it)) }, enabled)
    SwitchRow(stringResource(R.string.schedule_has_end_time), draft.hasEndTime, enabled) {
        onChange(draft.copy(hasEndTime = it))
    }
    if (draft.hasEndTime) {
        TimeField(stringResource(R.string.schedule_end_time), draft.endTime, { onChange(draft.copy(endTime = it)) }, enabled)
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
