package de.familyplanner.android.feature.leisure.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.IdeaFilter
import de.familyplanner.android.feature.leisure.domain.IdeaSetting
import de.familyplanner.android.feature.leisure.ui.labelRes

/** Je Eigenschaft „alle“ oder genau ein Wert (REQ-LEIS-004). */
@Composable
fun IdeaFilterRows(
    filter: IdeaFilter,
    onChange: (IdeaFilter) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterRow(
            title = stringResource(R.string.leisure_field_setting),
            options = listOf(IdeaSetting.INDOOR, IdeaSetting.OUTDOOR),
            selected = filter.setting,
            label = { stringResource(it.labelRes()) },
            onSelect = { onChange(filter.copy(setting = it)) },
        )
        FilterRow(
            title = stringResource(R.string.leisure_field_cost),
            options = IdeaCost.entries,
            selected = filter.cost,
            label = { stringResource(it.labelRes()) },
            onSelect = { onChange(filter.copy(cost = it)) },
        )
        FilterRow(
            title = stringResource(R.string.leisure_field_duration),
            options = IdeaDuration.entries,
            selected = filter.duration,
            label = { stringResource(it.labelRes()) },
            onSelect = { onChange(filter.copy(duration = it)) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> FilterRow(
    title: String,
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T?) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.leisure_filter_all)) },
            )
            options.forEach { option ->
                FilterChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(label(option)) })
            }
        }
    }
}
