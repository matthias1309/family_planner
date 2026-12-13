package de.familyplanner.android.feature.leisure.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.feature.leisure.LeisureSection
import de.familyplanner.android.feature.leisure.LeisureSections
import de.familyplanner.android.feature.leisure.R
import org.koin.compose.koinInject

/** „Freizeit“ mit dem Umschalter *Ideen | Kalender* (ADR-0021 Nr. 2). */
@Composable
fun LeisureHome(
    ideas: @Composable () -> Unit,
    calendar: @Composable () -> Unit,
    sections: LeisureSections = koinInject(),
) {
    val selected by sections.selected.collectAsStateWithLifecycle()
    LeisureHomeScreen(selected, sections::select, ideas, calendar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeisureHomeScreen(
    selected: LeisureSection,
    onSelect: (LeisureSection) -> Unit,
    ideas: @Composable () -> Unit,
    calendar: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.leisure_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
            LeisureSection.entries.forEachIndexed { index, section ->
                SegmentedButton(
                    selected = section == selected,
                    onClick = { onSelect(section) },
                    shape = SegmentedButtonDefaults.itemShape(index, LeisureSection.entries.size),
                ) {
                    val label = if (section == LeisureSection.IDEAS) R.string.leisure_tab_ideas else R.string.leisure_tab_calendar
                    Text(stringResource(label))
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when (selected) {
                LeisureSection.IDEAS -> ideas()
                LeisureSection.CALENDAR -> calendar()
            }
        }
    }
}
