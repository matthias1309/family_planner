package de.familyplanner.android.feature.meals.ui.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import de.familyplanner.android.feature.meals.domain.recipe.Diet
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType

/** Mahlzeiten als Chips, für Liste und Editor. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealTypeChips(
    selected: Set<MealType>,
    onToggle: (MealType) -> Unit,
    enabled: Boolean = true,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MealType.entries.forEach { type ->
            FilterChip(selected = type in selected, onClick = { onToggle(type) }, label = { Text(type.label) }, enabled = enabled)
        }
    }
}

/** Hauptzutaten als Chips; ist [maxSelected] erreicht, sind die übrigen gesperrt. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MainIngredientChips(
    selected: Set<MainIngredient>,
    onToggle: (MainIngredient) -> Unit,
    enabled: Boolean = true,
    maxSelected: Int? = null,
) {
    val isFull = maxSelected != null && selected.size >= maxSelected
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MainIngredient.entries.forEach { ingredient ->
            val isSelected = ingredient in selected
            FilterChip(
                selected = isSelected,
                onClick = { onToggle(ingredient) },
                label = { Text(ingredient.label) },
                enabled = enabled && (isSelected || !isFull),
            )
        }
    }
}

/** Ernährungsformen als Chips; [locked] sind sichtbar, aber nicht umschaltbar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DietChips(
    selected: Set<Diet>,
    onToggle: (Diet) -> Unit,
    enabled: Boolean = true,
    locked: Set<Diet> = emptySet(),
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Diet.entries.forEach { diet ->
            FilterChip(
                selected = diet in selected,
                onClick = { onToggle(diet) },
                label = { Text(diet.label) },
                enabled = enabled && diet !in locked,
            )
        }
    }
}
