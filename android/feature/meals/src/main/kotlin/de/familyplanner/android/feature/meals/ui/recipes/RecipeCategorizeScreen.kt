package de.familyplanner.android.feature.meals.ui.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.core.ui.components.SubmitButton
import de.familyplanner.android.feature.meals.R
import de.familyplanner.android.feature.meals.domain.recipe.RecipeLimits
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.ui.image.RecipeThumbnail
import de.familyplanner.android.feature.meals.ui.recipe.DietChips
import de.familyplanner.android.feature.meals.ui.recipe.MainIngredientChips
import de.familyplanner.android.feature.meals.ui.recipe.MealTypeChips
import org.koin.androidx.compose.koinViewModel

private val THUMBNAIL_SIZE = 96.dp
private const val INGREDIENT_LINES_MAX = 3

@Composable
fun RecipeCategorizeRoute(onDone: () -> Unit) {
    val viewModel = koinViewModel<RecipeCategorizeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    RecipeCategorizeScreen(state, viewModel::onEvent, onDone)
}

@Composable
fun RecipeCategorizeScreen(
    state: RecipeCategorizeUiState,
    onEvent: (RecipeCategorizeEvent) -> Unit,
    onDone: () -> Unit,
) {
    val scroll = rememberScrollState()
    // Das nächste Rezept beginnt oben.
    LaunchedEffect(state.index) { scroll.scrollTo(0) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.categorize_title), style = MaterialTheme.typography.headlineMedium)
        val recipe = state.current
        when {
            state.isLoading -> CircularProgressIndicator()
            state.loadError != null -> LoadFailed(state.loadError, onEvent)
            recipe == null -> Finished(state, onDone)
            else -> Assignment(state, recipe, onEvent)
        }
        if (!state.isFinished) {
            // Während des Speicherns gesperrt, sonst bricht das Verlassen die Anfrage ab.
            TextButton(onClick = onDone, enabled = !state.isBusy) { Text(stringResource(R.string.categorize_back)) }
        }
    }
}

@Composable
private fun LoadFailed(
    error: AppError,
    onEvent: (RecipeCategorizeEvent) -> Unit,
) {
    ErrorText(error)
    if (error != AppError.Forbidden) {
        OutlinedButton(onClick = { onEvent(RecipeCategorizeEvent.Retry) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.categorize_retry))
        }
    }
}

@Composable
private fun Finished(
    state: RecipeCategorizeUiState,
    onDone: () -> Unit,
) {
    val text =
        if (state.queue.isEmpty()) {
            stringResource(R.string.categorize_all_assigned)
        } else {
            pluralStringResource(R.plurals.categorize_finished, state.saved, state.saved)
        }
    Text(text, style = MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.categorize_done)) }
}

@Composable
private fun Assignment(
    state: RecipeCategorizeUiState,
    recipe: RecipeSummary,
    onEvent: (RecipeCategorizeEvent) -> Unit,
) {
    Text(
        stringResource(R.string.categorize_progress, state.index + 1, state.queue.size),
        style = MaterialTheme.typography.bodyMedium,
    )
    RecipeHeader(recipe)
    Choice(state, onEvent)
    ErrorText(state.error)
    SubmitButton(
        text = stringResource(R.string.categorize_confirm),
        enabled = state.canConfirm,
        loading = state.isBusy,
        onClick = { onEvent(RecipeCategorizeEvent.Confirm) },
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedButton(
        onClick = { onEvent(RecipeCategorizeEvent.Skip) },
        enabled = !state.isBusy,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.categorize_skip)) }
}

@Composable
private fun RecipeHeader(recipe: RecipeSummary) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RecipeThumbnail(recipe.id, recipe.imageId, THUMBNAIL_SIZE, Modifier.padding(end = 12.dp))
        Text(recipe.name, style = MaterialTheme.typography.titleLarge)
    }
    Text(
        recipe.ingredientNames.joinToString(", "),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = INGREDIENT_LINES_MAX,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Choice(
    state: RecipeCategorizeUiState,
    onEvent: (RecipeCategorizeEvent) -> Unit,
) {
    Text(stringResource(R.string.recipe_meal_type_label), style = MaterialTheme.typography.titleMedium)
    MealTypeChips(
        selected = state.categories.mealTypes,
        onToggle = { onEvent(RecipeCategorizeEvent.MealTypeToggled(it)) },
        enabled = !state.isBusy,
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.recipe_main_ingredient_limited_label), style = MaterialTheme.typography.titleMedium)
        if (state.isSuggestion) {
            Text(
                stringResource(R.string.categorize_suggestion),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
    MainIngredientChips(
        selected = state.categories.mainIngredients,
        onToggle = { onEvent(RecipeCategorizeEvent.MainIngredientToggled(it)) },
        enabled = !state.isBusy,
        maxSelected = RecipeLimits.MAIN_INGREDIENTS_MAX,
    )
    Text(stringResource(R.string.recipe_diet_label), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.recipe_diet_hint), style = MaterialTheme.typography.bodySmall)
    DietChips(
        selected = state.categories.diets,
        onToggle = { onEvent(RecipeCategorizeEvent.DietToggled(it)) },
        enabled = !state.isBusy,
        locked = state.categories.lockedDiets,
    )
}
