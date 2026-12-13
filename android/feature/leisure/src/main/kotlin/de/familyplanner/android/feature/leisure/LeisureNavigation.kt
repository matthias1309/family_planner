package de.familyplanner.android.feature.leisure

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditArgs
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditScreenRoute
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailArgs
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailScreenRoute
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryArgs
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryScreenRoute
import de.familyplanner.android.feature.leisure.ui.diary.DiaryRoute
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditArgs
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditScreenRoute
import de.familyplanner.android.feature.leisure.ui.home.LeisureHome
import de.familyplanner.android.feature.leisure.ui.list.IdeaListRoute
import kotlinx.serialization.Serializable

/** Hauptbereich „Freizeit“ (ADR-0021, ADR-0024): Ideen, Kalender und Tagebuch. */
@Serializable
data object LeisureHomeRoute

@Serializable
data class IdeaDetailRoute(
    val ideaId: String,
)

@Serializable
data class DiaryEntryRoute(
    val entryId: String,
)

/** [ideaId] `null` = neue Idee. */
@Serializable
data class IdeaEditRoute(
    val ideaId: String? = null,
)

/** [activityId] `null` = neu einplanen, sonst verschieben. */
@Serializable
data class ActivityEditRoute(
    val ideaId: String,
    val activityId: String? = null,
)

/** [calendarContent] füllt den Reiter „Kalender“; die App setzt ihn ein, die Module kennen sich nicht. */
fun NavGraphBuilder.leisureGraph(
    navController: NavHostController,
    calendarContent: @Composable () -> Unit = {},
) {
    composable<LeisureHomeRoute> {
        LeisureHome(
            ideas = {
                IdeaListRoute(
                    onOpen = { navController.navigate(IdeaDetailRoute(it)) },
                    onCreate = { navController.navigate(IdeaEditRoute()) },
                )
            },
            calendar = calendarContent,
            diary = { DiaryRoute(onOpen = { navController.navigate(DiaryEntryRoute(it)) }) },
        )
    }
    composable<DiaryEntryRoute> { entry ->
        DiaryEntryScreenRoute(
            args = DiaryEntryArgs(entry.toRoute<DiaryEntryRoute>().entryId),
            onRepeat = { navController.navigate(IdeaDetailRoute(it)) },
            onDone = { navController.popBackStack() },
        )
    }
    composable<IdeaDetailRoute> { entry ->
        val ideaId = entry.toRoute<IdeaDetailRoute>().ideaId
        IdeaDetailScreenRoute(
            args = IdeaDetailArgs(ideaId),
            onEdit = { navController.navigate(IdeaEditRoute(it)) },
            onPlan = { navController.navigate(ActivityEditRoute(ideaId, it)) },
            onDone = { navController.popBackStack() },
        )
    }
    composable<IdeaEditRoute> { entry ->
        IdeaEditScreenRoute(IdeaEditArgs(entry.toRoute<IdeaEditRoute>().ideaId), onDone = { navController.popBackStack() })
    }
    composable<ActivityEditRoute> { entry ->
        val route = entry.toRoute<ActivityEditRoute>()
        ActivityEditScreenRoute(ActivityEditArgs(route.ideaId, route.activityId), onDone = { navController.popBackStack() })
    }
}
