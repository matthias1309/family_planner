package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import de.familyplanner.core.error.validatedName
import de.familyplanner.core.member.MemberId
import de.familyplanner.meals.attendance.ZONE
import de.familyplanner.meals.plan.DISH_NAME_MAX
import de.familyplanner.meals.plan.Ingredient
import de.familyplanner.meals.plan.validatedIngredients
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

/** What a caller wants to store; validated and completed by [RecipeService]. */
data class RecipeInput(
    val name: String,
    val servings: Int,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val sourceUrl: String?,
    /** Null keeps the stored value (older apps do not know the field), see ADR-0026. */
    val mealTypes: List<MealType>? = null,
    val mainIngredients: List<MainIngredient>? = null,
    val diets: List<Diet>? = null,
)

class RecipeService(
    private val recipes: RecipeRepository,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val log = LoggerFactory.getLogger(RecipeService::class.java)

    suspend fun list(query: String?): List<RecipeSummary> =
        matchingRecipes(recipes.findAllSummaries(LocalDate.ofInstant(clock.instant(), ZONE)), query)

    suspend fun get(id: RecipeId): Recipe = recipes.findById(id) ?: throw AppException.NotFound(RECIPE_NOT_FOUND)

    suspend fun create(
        createdBy: MemberId,
        input: RecipeInput,
    ): Recipe {
        val recipe = validated(RecipeId(newId()), createdBy, input, RecipeCategories())
        requireSaved(recipes.createIfNameFree(recipe, clock.instant()))
        log.info("Recipe created: {}", recipe.id.value)
        return recipe
    }

    suspend fun update(
        id: RecipeId,
        input: RecipeInput,
    ): Recipe {
        val existing = get(id)
        val recipe = validated(id, existing.createdBy, input, existing.categories)
        requireSaved(recipes.updateIfNameFree(recipe, clock.instant()))
        log.info("Recipe updated: {}", id.value)
        return recipe.copy(imageId = existing.imageId)
    }

    /** Parents only (checked by the route); touches neither ingredients nor steps. Null [diets] keeps the stored ones. */
    suspend fun saveCategories(
        id: RecipeId,
        mealTypes: List<MealType>,
        mainIngredients: List<MainIngredient>,
        diets: List<Diet>? = null,
    ) {
        val change = CategoryChange(mealTypes, mainIngredients, diets)
        // Everything that can be invalid is in the request itself: 400 comes before 404.
        RecipeCategories().changedBy(change)
        if (!recipes.saveCategories(id, clock.instant()) { it.changedBy(change) }) throw AppException.NotFound(RECIPE_NOT_FOUND)
        log.info("Recipe categories saved: {}", id.value)
    }

    suspend fun delete(id: RecipeId) {
        if (!recipes.delete(id)) throw AppException.NotFound(RECIPE_NOT_FOUND)
        log.info("Recipe deleted: {}", id.value)
    }

    private fun validated(
        id: RecipeId,
        createdBy: MemberId,
        input: RecipeInput,
        stored: RecipeCategories,
    ): Recipe {
        val name = validatedName(input.name, "Name", DISH_NAME_MAX)
        val servings = validatedServings(input.servings)
        val ingredients = validatedIngredients(input.ingredients)
        if (ingredients.isEmpty()) throw AppException.Validation("Bitte mindestens eine Zutat angeben")
        val steps = validatedSteps(input.steps)
        val sourceUrl = validatedSourceUrl(input.sourceUrl)
        val categories = stored.changedBy(CategoryChange(input.mealTypes, input.mainIngredients, input.diets))
        return Recipe(id, name, servings, ingredients, steps, sourceUrl, createdBy, categories = categories)
    }

    private fun requireSaved(outcome: RecipeSaveOutcome) {
        val error =
            when (outcome) {
                RecipeSaveOutcome.SAVED -> return
                RecipeSaveOutcome.NAME_TAKEN -> AppException.Conflict("Ein Rezept mit diesem Namen gibt es schon")
                RecipeSaveOutcome.NOT_FOUND -> AppException.NotFound(RECIPE_NOT_FOUND)
            }
        throw error
    }

    private companion object {
        const val RECIPE_NOT_FOUND = "Rezept nicht gefunden"
    }
}
