package de.familyplanner.android.feature.leisure

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailArgs
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailScreenRoute
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditArgs
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditScreenRoute
import de.familyplanner.android.feature.leisure.ui.list.IdeaListRoute
import kotlinx.serialization.Serializable

/** Hauptbereich „Freizeit“ (ADR-0021): die Ideenliste. */
@Serializable
data object LeisureHomeRoute

@Serializable
data class IdeaDetailRoute(
    val ideaId: String,
)

/** [ideaId] `null` = neue Idee. */
@Serializable
data class IdeaEditRoute(
    val ideaId: String? = null,
)

fun NavGraphBuilder.leisureGraph(navController: NavHostController) {
    composable<LeisureHomeRoute> {
        IdeaListRoute(
            onOpen = { navController.navigate(IdeaDetailRoute(it)) },
            onCreate = { navController.navigate(IdeaEditRoute()) },
        )
    }
    composable<IdeaDetailRoute> { entry ->
        IdeaDetailScreenRoute(
            args = IdeaDetailArgs(entry.toRoute<IdeaDetailRoute>().ideaId),
            onEdit = { navController.navigate(IdeaEditRoute(it)) },
            onDone = { navController.popBackStack() },
        )
    }
    composable<IdeaEditRoute> { entry ->
        IdeaEditScreenRoute(IdeaEditArgs(entry.toRoute<IdeaEditRoute>().ideaId), onDone = { navController.popBackStack() })
    }
}
