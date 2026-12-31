package de.familyplanner.android.feature.meals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import de.familyplanner.android.feature.meals.domain.plan.CourseType
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.ui.dish.DishEditArgs
import de.familyplanner.android.feature.meals.ui.dish.DishEditEvent
import de.familyplanner.android.feature.meals.ui.dish.DishEditRoute
import de.familyplanner.android.feature.meals.ui.plan.WeekPlanRoute
import de.familyplanner.android.feature.meals.ui.profile.ProfileEditRoute
import de.familyplanner.android.feature.meals.ui.profiles.ProfilesRoute
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditRoute
import de.familyplanner.android.feature.meals.ui.recipe.RecipeListArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeViewArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeViewRoute
import de.familyplanner.android.feature.meals.ui.recipes.RecipeCategorizeRoute
import de.familyplanner.android.feature.meals.ui.recipes.RecipeImageBackfillRoute
import de.familyplanner.android.feature.meals.ui.recipes.RecipeListRoute
import de.familyplanner.android.feature.meals.ui.settings.DeadlineSettingsRoute
import de.familyplanner.android.feature.meals.ui.shopping.ShoppingListArgs
import de.familyplanner.android.feature.meals.ui.shopping.ShoppingListRoute
import de.familyplanner.android.feature.meals.ui.week.WeekOverviewRoute
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data object WeekPlanRoute

/** [date] als ISO-Datum (`yyyy-MM-dd`); [dishId] `null` = neues Gericht; [cookId] Vorauswahl (Stellvertretung/Kind). */
@Serializable
data class DishEditRoute(
    val date: String,
    val dishId: String? = null,
    val cookId: String? = null,
)

/** [pick]: Rezept für den Gericht-Editor wählen (Ergebnis über [PICKED_RECIPE_KEY]). */
@Serializable
data class RecipeListRoute(
    val pick: Boolean = false,
    /** [MealType]-Name als Vorauswahl (REQ-MEAL-089). */
    val mealType: String? = null,
)

/** Rezeptbilder für bestehende Rezepte nachholen (nur Eltern, REQ-MEAL-078). */
@Serializable
data object RecipeImageBackfillRoute

/** Bestehende Rezepte nacheinander zuordnen (nur Eltern, REQ-MEAL-092). */
@Serializable
data object RecipeCategorizeRoute

/** [dishDate] ISO-Datum; mit [dishId]: Ansicht zu einem Gericht (REQ-MEAL-063). */
@Serializable
data class RecipeViewRoute(
    val recipeId: String,
    val dishDate: String? = null,
    val dishId: String? = null,
    /** [CourseType]-Name, wenn die Ansicht zur Vor- oder Nachspeise gehört. */
    val course: String? = null,
)

/** [recipeId] `null` = neues Rezept; [importText] geteilter Text/Link für den Import (ADR-0012). */
@Serializable
data class RecipeEditRoute(
    val recipeId: String? = null,
    val importText: String? = null,
)

/** Öffnet den Editor „Neues Rezept“ mit Import (Teilen-Menü). */
fun NavHostController.openRecipeImport(text: String) = navigate(RecipeEditRoute(importText = text))

internal const val PICKED_RECIPE_KEY = "pickedRecipeId"

/** Für welchen Teil des Gerichts ein Rezept gewählt wird; `null` = Hauptgericht. */
internal const val PICK_COURSE_KEY = "pickCourse"

private fun courseOf(name: String?): CourseType? = CourseType.entries.firstOrNull { it.name == name }

internal fun mealTypeFor(course: CourseType?): MealType =
    when (course) {
        null -> MealType.MAIN
        CourseType.STARTER -> MealType.STARTER
        CourseType.DESSERT -> MealType.DESSERT
    }

/** [weekStart] ISO-Datum (Montag); `null` = Planwoche. */
@Serializable
data class ShoppingListRoute(
    val weekStart: String? = null,
)

@Serializable
data object WeekOverviewRoute

@Serializable
data object ProfilesRoute

@Serializable
data class ProfileEditRoute(
    val memberId: String,
)

@Serializable
data object DeadlineSettingsRoute

/** Hauptbereich „Essen“ (ADR-0014): Einstieg in alle Essens-Funktionen. */
@Serializable
data object MealsHomeRoute

/** Öffnet den Essensplan ohne doppelten Eintrag, falls ein gespeicherter Stack ihn schon enthält. */
fun NavHostController.openWeekPlan() = navigate(WeekPlanRoute) { launchSingleTop = true }

@Composable
fun MealsHomeScreen(
    onOpenPlan: () -> Unit,
    onOpenWeek: () -> Unit,
    onOpenRecipes: () -> Unit,
    onOpenShopping: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.meals_home_title), style = MaterialTheme.typography.headlineMedium)
        Button(onClick = onOpenPlan, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_plan))
        }
        OutlinedButton(onClick = onOpenShopping, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_shopping))
        }
        OutlinedButton(onClick = onOpenRecipes, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_recipes))
        }
        OutlinedButton(onClick = onOpenWeek, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_attendance))
        }
    }
}

fun NavGraphBuilder.mealsGraph(navController: NavHostController) {
    recipeGraph(navController)
    composable<MealsHomeRoute> {
        MealsHomeScreen(
            onOpenPlan = { navController.navigate(WeekPlanRoute) },
            onOpenWeek = { navController.navigate(WeekOverviewRoute) },
            onOpenRecipes = { navController.navigate(RecipeListRoute()) },
            onOpenShopping = { navController.navigate(ShoppingListRoute()) },
        )
    }
    composable<WeekPlanRoute> {
        WeekPlanRoute(
            onOpenEditor = { args -> navController.navigate(DishEditRoute(args.date.toString(), args.dishId, args.cookId)) },
            onOpenRecipe = { args ->
                navController.navigate(
                    RecipeViewRoute(args.recipeId, args.dishDate?.toString(), args.dishId, args.course?.name),
                )
            },
            onBack = { navController.popBackStack() },
            onOpenShopping = { week -> navController.navigate(ShoppingListRoute(week.toString())) },
        )
    }
    composable<ShoppingListRoute> { entry ->
        val route = entry.toRoute<ShoppingListRoute>()
        ShoppingListRoute(ShoppingListArgs(route.weekStart?.let(LocalDate::parse)), onBack = { navController.popBackStack() })
    }
    composable<DishEditRoute> { entry ->
        val route = entry.toRoute<DishEditRoute>()
        val picked by entry.savedStateHandle.getStateFlow<String?>(PICKED_RECIPE_KEY, null).collectAsStateWithLifecycle()
        DishEditRoute(
            args = DishEditArgs(LocalDate.parse(route.date), route.dishId, route.cookId),
            pickedRecipe =
                picked?.let { DishEditEvent.RecipePicked(it, courseOf(entry.savedStateHandle[PICK_COURSE_KEY])) },
            onRecipeConsumed = { entry.savedStateHandle[PICKED_RECIPE_KEY] = null },
            onPickRecipe = { course ->
                // Das Ziel übersteht so auch eine Rotation, während die Rezeptliste offen ist.
                entry.savedStateHandle[PICK_COURSE_KEY] = course?.name
                navController.navigate(RecipeListRoute(pick = true, mealType = mealTypeFor(course).name))
            },
            onDone = { navController.popBackStack() },
        )
    }
    composable<WeekOverviewRoute> {
        WeekOverviewRoute(
            onManage = { navController.navigate(ProfilesRoute) },
            onSettings = { navController.navigate(DeadlineSettingsRoute) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<ProfilesRoute> {
        ProfilesRoute(
            onEdit = { navController.navigate(ProfileEditRoute(it)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<ProfileEditRoute> { entry ->
        ProfileEditRoute(memberId = entry.toRoute<ProfileEditRoute>().memberId, onBack = { navController.popBackStack() })
    }
    composable<DeadlineSettingsRoute> { DeadlineSettingsRoute(onBack = { navController.popBackStack() }) }
}

private fun NavGraphBuilder.recipeGraph(navController: NavHostController) {
    composable<RecipeListRoute> { entry ->
        val route = entry.toRoute<RecipeListRoute>()
        val pick = route.pick
        RecipeListRoute(
            args = RecipeListArgs(pick, MealType.entries.firstOrNull { it.name == route.mealType }),
            onOpen = { id ->
                if (pick) {
                    navController.previousBackStackEntry?.savedStateHandle?.set(PICKED_RECIPE_KEY, id)
                    navController.popBackStack()
                } else {
                    navController.navigate(RecipeViewRoute(id))
                }
            },
            onCreate = { navController.navigate(RecipeEditRoute()) },
            onBackfill = { navController.navigate(RecipeImageBackfillRoute) },
            onCategorize = { navController.navigate(RecipeCategorizeRoute) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<RecipeImageBackfillRoute> {
        RecipeImageBackfillRoute(
            onOpenRecipe = { navController.navigate(RecipeEditRoute(it)) },
            onDone = { navController.popBackStack() },
        )
    }
    composable<RecipeCategorizeRoute> {
        RecipeCategorizeRoute(onDone = { navController.popBackStack() })
    }
    composable<RecipeViewRoute> { entry ->
        val route = entry.toRoute<RecipeViewRoute>()
        RecipeViewRoute(
            args =
                RecipeViewArgs(route.recipeId, route.dishDate?.let(LocalDate::parse), route.dishId, courseOf(route.course)),
            onEdit = { navController.navigate(RecipeEditRoute(it)) },
            onDone = { navController.popBackStack() },
        )
    }
    composable<RecipeEditRoute> { entry ->
        val route = entry.toRoute<RecipeEditRoute>()
        RecipeEditRoute(RecipeEditArgs(route.recipeId, route.importText), onDone = { navController.popBackStack() })
    }
}
