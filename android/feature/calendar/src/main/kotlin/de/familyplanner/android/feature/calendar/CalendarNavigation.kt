package de.familyplanner.android.feature.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.EntryOrigin
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditArgs
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditScreenRoute
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailArgs
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailScreenRoute
import de.familyplanner.android.feature.calendar.ui.list.CalendarEvent
import de.familyplanner.android.feature.calendar.ui.list.CalendarScreen
import de.familyplanner.android.feature.calendar.ui.list.CalendarViewModel
import kotlinx.serialization.Serializable
import org.koin.androidx.compose.koinViewModel

/** Herkunft, zu der ein Tipp führt; `null` = der Kalender zeigt den Eintrag selbst. */
internal fun sourceToOpen(
    entry: CalendarEntry,
    isOffline: Boolean,
): EntryOrigin? = entry.origin.takeUnless { isOffline }

@Serializable
data class CalendarEntryRoute(
    val entryId: String,
)

/** [entryId] `null` = neuer freier Termin. */
@Serializable
data class CalendarEntryEditRoute(
    val entryId: String? = null,
)

/**
 * Inhalt für den Reiter „Kalender“ (ADR-0021). [onOpenSource] erhält die Herkunft eines Eintrags und meldet,
 * ob es ein Ziel dafür gibt; sonst zeigt der Kalender den Eintrag lesend.
 */
@Composable
fun CalendarRoute(
    navController: NavHostController,
    onOpenSource: (EntryOrigin) -> Boolean,
    viewModel: CalendarViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(CalendarEvent.Refresh) }
    CalendarScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpen = { entry ->
            val origin = sourceToOpen(entry, state.isOffline)
            if (origin == null || !onOpenSource(origin)) navController.navigate(CalendarEntryRoute(entry.id))
        },
        onAdd = { navController.navigate(CalendarEntryEditRoute()) },
    )
}

fun NavGraphBuilder.calendarGraph(navController: NavHostController) {
    composable<CalendarEntryRoute> { entry ->
        EntryDetailScreenRoute(
            args = EntryDetailArgs(entry.toRoute<CalendarEntryRoute>().entryId),
            onEdit = { navController.navigate(CalendarEntryEditRoute(it)) },
            onDone = { navController.popBackStack() },
        )
    }
    composable<CalendarEntryEditRoute> { entry ->
        EntryEditScreenRoute(
            args = EntryEditArgs(entry.toRoute<CalendarEntryEditRoute>().entryId),
            onDone = { navController.popBackStack() },
        )
    }
}
