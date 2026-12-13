package de.familyplanner.android.feature.calendar.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.familyplanner.android.feature.calendar.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private const val DAYS_PER_WEEK = 7
private val CellHeight = 44.dp
private val MonthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.GERMANY)
private val DayFormat = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMANY)

/** Raster Montag bis Sonntag; Tage mit Terminen sind fett und haben einen Punkt (REQ-CAL-001). */
@Composable
fun MonthGrid(
    state: CalendarUiState,
    months: List<YearMonth>,
    counts: Map<LocalDate, Int>,
    onEvent: (CalendarEvent) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        MonthHeader(state.month, months) { onEvent(CalendarEvent.ShowMonth(it)) }
        Row {
            DayOfWeek.entries.forEach {
                Text(
                    it.getDisplayName(TextStyle.SHORT, Locale.GERMANY),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val leading: List<LocalDate?> =
            List(
                state.month
                    .atDay(1)
                    .dayOfWeek.value - 1,
            ) { null }
        val days = leading + (1..state.month.lengthOfMonth()).map(state.month::atDay)
        days.chunked(DAYS_PER_WEEK).forEach { week ->
            Row {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        DayCell(day, counts[day] ?: 0, state, Modifier.weight(1f)) { onEvent(CalendarEvent.SelectDay(day)) }
                    }
                }
                repeat(DAYS_PER_WEEK - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MonthHeader(
    month: YearMonth,
    months: List<YearMonth>,
    onShow: (YearMonth) -> Unit,
) {
    val previous = stringResource(R.string.calendar_previous_month)
    val next = stringResource(R.string.calendar_next_month)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(
            onClick = { onShow(month.minusMonths(1)) },
            enabled = month.minusMonths(1) in months,
            modifier = Modifier.semantics { contentDescription = previous },
        ) { Text("‹") }
        Text(
            MonthFormat.format(month),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { onShow(month.plusMonths(1)) },
            enabled = month.plusMonths(1) in months,
            modifier = Modifier.semantics { contentDescription = next },
        ) { Text("›") }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    count: Int,
    state: CalendarUiState,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val date = DayFormat.format(day)
    val description = if (count == 0) date else pluralStringResource(R.plurals.calendar_day_entries, count, date, count)
    val isSelected = day == state.selectedDay
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier =
            modifier
                .height(CellHeight)
                .background(if (isSelected) colors.primaryContainer else Color.Transparent, MaterialTheme.shapes.small)
                .border(1.dp, if (day == state.today) colors.primary else Color.Transparent, MaterialTheme.shapes.small)
                .clickable(onClick = onClick)
                .semantics {
                    contentDescription = description
                    selected = isSelected
                },
    ) {
        Text(day.dayOfMonth.toString(), fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal)
        Text(if (count > 0) "•" else " ", color = colors.primary, style = MaterialTheme.typography.labelSmall)
    }
}
