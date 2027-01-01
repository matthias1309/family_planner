package de.familyplanner.android.feature.meals.ui.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.feature.meals.R
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.RecipeLimits

/** Mahlzeit, Hauptzutat und Ernährungsform im Editor, mit Vorschlag aus den Zutaten (REQ-MEAL-086, -087, -093). */
@Composable
internal fun RecipeCategorySection(
    state: RecipeEditUiState,
    onEvent: (RecipeEditEvent) -> Unit,
) {
    val enabled = !state.isBusy && !state.isImporting
    Text(stringResource(R.string.recipe_meal_type_label), style = MaterialTheme.typography.titleSmall)
    MealTypeChips(state.categories.mealTypes, { onEvent(RecipeCategoryEvent.MealTypeToggled(it)) }, enabled)
    Text(stringResource(R.string.recipe_main_ingredient_limited_label), style = MaterialTheme.typography.titleSmall)
    MainIngredientChips(
        selected = state.categories.mainIngredients,
        onToggle = { onEvent(RecipeCategoryEvent.MainIngredientToggled(it)) },
        enabled = enabled,
        maxSelected = RecipeLimits.MAIN_INGREDIENTS_MAX,
    )
    val suggestion = state.suggestion
    if (suggestion.isNotEmpty()) SuggestionRow(suggestion, enabled) { onEvent(RecipeCategoryEvent.SuggestionAccepted) }
    Text(stringResource(R.string.recipe_diet_label), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(R.string.recipe_diet_hint), style = MaterialTheme.typography.bodySmall)
    DietChips(
        selected = state.categories.diets,
        onToggle = { onEvent(RecipeCategoryEvent.DietToggled(it)) },
        enabled = enabled,
        locked = state.categories.lockedDiets,
    )
}

@Composable
private fun SuggestionRow(
    suggestion: Set<MainIngredient>,
    enabled: Boolean,
    onAccept: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.recipe_suggestion, suggestion.joinToString { it.label }))
        TextButton(onClick = onAccept, enabled = enabled) { Text(stringResource(R.string.recipe_suggestion_accept)) }
    }
}
