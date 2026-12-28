package de.familyplanner.android.feature.meals.ui.dish

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.familyplanner.android.feature.meals.R
import de.familyplanner.android.feature.meals.domain.plan.CourseType
import de.familyplanner.android.feature.meals.domain.plan.PlanLimits

private const val COURSE_INGREDIENT_MIN_LINES = 2

/** Vor- und Nachspeise unter dem Hauptgericht (REQ-MEAL-081, ADR-0025), in der Reihenfolge des Essens. */
@Composable
internal fun CourseSections(
    state: DishEditUiState,
    onEvent: (DishEditEvent) -> Unit,
    onPickRecipe: (CourseType) -> Unit,
) {
    val send = { event: CourseEvent -> onEvent(DishEditEvent.Course(event)) }
    CourseType.entries.forEach { type ->
        val form = state.courses[type]
        if (form != null) {
            CourseSection(state, type, form, send, onPickRecipe = { onPickRecipe(type) })
        } else if (!state.fieldsLocked) {
            OutlinedButton(onClick = { send(CourseEvent.Add(type)) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.dish_course_add, type.label))
            }
        }
    }
}

@Composable
private fun CourseSection(
    state: DishEditUiState,
    type: CourseType,
    form: CourseForm,
    send: (CourseEvent) -> Unit,
    onPickRecipe: () -> Unit,
) {
    HorizontalDivider()
    Text(type.label, style = MaterialTheme.typography.titleMedium)
    if (!state.fieldsLocked) {
        RecipeLink(
            recipeId = form.recipeId,
            recipe = form.recipe,
            servings = form.servings,
            enabled = state.canUseRecipe,
            onPick = onPickRecipe,
            onServings = { send(CourseEvent.ServingsChanged(type, it)) },
            onClear = { send(CourseEvent.ClearRecipe(type)) },
            pickDescription = stringResource(R.string.dish_course_pick, type.label),
            clearDescription = stringResource(R.string.dish_course_clear, type.label),
        )
    }
    OutlinedTextField(
        value = form.name,
        onValueChange = { send(CourseEvent.NameChanged(type, it)) },
        label = { Text(stringResource(R.string.dish_course_name, type.label)) },
        singleLine = true,
        enabled = !state.fieldsLocked,
        supportingText = { Text("${form.name.length}/${PlanLimits.NAME_MAX}") },
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = form.ingredientsText,
        onValueChange = { send(CourseEvent.IngredientsChanged(type, it)) },
        label = { Text(stringResource(R.string.dish_course_ingredients, type.label)) },
        singleLine = false,
        minLines = COURSE_INGREDIENT_MIN_LINES,
        enabled = !state.fieldsLocked,
        modifier = Modifier.fillMaxWidth(),
    )
    if (!state.fieldsLocked) {
        TextButton(onClick = { send(CourseEvent.Remove(type)) }, enabled = state.canUseRecipe) {
            Text(stringResource(R.string.dish_course_remove, type.label))
        }
    }
}
