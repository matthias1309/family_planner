package de.familyplanner.android.feature.meals.ui.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.feature.meals.R
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSort
import de.familyplanner.android.feature.meals.ui.recipe.DietChips
import de.familyplanner.android.feature.meals.ui.recipe.MainIngredientChips
import de.familyplanner.android.feature.meals.ui.recipe.MealTypeChips

/** Chips über der Liste: Mahlzeit, aufklappbare Hauptzutaten und Ernährungsformen, Sortierung (REQ-MEAL-088, -090, -094). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecipeFilterBar(
    state: RecipeListUiState,
    onEvent: (RecipeListEvent) -> Unit,
) {
    Column {
        MealTypeChips(state.filter.mealTypes, { onEvent(RecipeListEvent.MealTypeToggled(it)) })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val count = state.filter.mainIngredients.size + state.filter.diets.size
            FilterChip(
                selected = count > 0,
                onClick = { onEvent(RecipeListEvent.FilterToggled) },
                label = {
                    val plain = stringResource(R.string.recipes_filter)
                    Text(if (count > 0) stringResource(R.string.recipes_filter_count, count) else plain)
                },
            )
            FilterChip(
                selected = state.sort == RecipeSort.LONGEST_AGO,
                onClick = { onEvent(RecipeListEvent.SortToggled) },
                label = { Text(stringResource(R.string.recipes_sort_longest_ago)) },
            )
        }
        // Außerhalb des aufklappbaren Teils: Sonst wirkt eine zugeklappt gefilterte Liste vollständig.
        if (state.filter.hidesUnchecked) {
            Text(stringResource(R.string.recipes_unchecked_hidden), style = MaterialTheme.typography.bodySmall)
        }
        if (state.showFilter) {
            Text(stringResource(R.string.recipe_main_ingredient_label), style = MaterialTheme.typography.titleSmall)
            MainIngredientChips(state.filter.mainIngredients, { onEvent(RecipeListEvent.MainIngredientToggled(it)) })
            Text(stringResource(R.string.recipe_diet_label), style = MaterialTheme.typography.titleSmall)
            DietChips(state.filter.diets, { onEvent(RecipeListEvent.DietToggled(it)) })
        }
    }
}
