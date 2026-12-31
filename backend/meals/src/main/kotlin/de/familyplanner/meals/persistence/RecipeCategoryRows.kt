package de.familyplanner.meals.persistence

import de.familyplanner.meals.plan.DishStatus
import de.familyplanner.meals.recipe.MainIngredient
import de.familyplanner.meals.recipe.MealType
import de.familyplanner.meals.recipe.RecipeCategories
import de.familyplanner.meals.recipe.RecipeId
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.LocalDate

/** Categories by recipe ID, in declaration order; `confirmed` comes from the recipe row. */
internal fun recipeCategoriesOf(rows: Map<String, Boolean>): Map<String, RecipeCategories> {
    val mealTypes = mealTypesOf(rows.keys.toList())
    val mainIngredients = mainIngredientsOf(rows.keys.toList())
    return rows.mapValues { (id, confirmed) ->
        RecipeCategories(
            mealTypes = mealTypes[id].orEmpty().ifEmpty { listOf(MealType.MAIN) },
            mainIngredients = mainIngredients[id].orEmpty(),
            confirmed = confirmed,
        )
    }
}

private fun mealTypesOf(recipeIds: List<String>): Map<String, List<MealType>> =
    MealRecipeMealTypesTable
        .selectAll()
        .where { MealRecipeMealTypesTable.recipeId inList recipeIds }
        .groupBy({ it[MealRecipeMealTypesTable.recipeId] }) { MealType.valueOf(it[MealRecipeMealTypesTable.mealType]) }
        .mapValues { (_, values) -> values.sorted() }

private fun mainIngredientsOf(recipeIds: List<String>): Map<String, List<MainIngredient>> =
    MealRecipeMainIngredientsTable
        .selectAll()
        .where { MealRecipeMainIngredientsTable.recipeId inList recipeIds }
        .groupBy({ it[MealRecipeMainIngredientsTable.recipeId] }) {
            MainIngredient.valueOf(it[MealRecipeMainIngredientsTable.mainIngredient])
        }.mapValues { (_, values) -> values.sorted() }

internal fun JdbcTransaction.insertCategories(
    recipeId: RecipeId,
    categories: RecipeCategories,
) {
    MealRecipeMealTypesTable.batchInsert(categories.mealTypes) {
        this[MealRecipeMealTypesTable.recipeId] = recipeId.value
        this[MealRecipeMealTypesTable.mealType] = it.name
    }
    MealRecipeMainIngredientsTable.batchInsert(categories.mainIngredients) {
        this[MealRecipeMainIngredientsTable.recipeId] = recipeId.value
        this[MealRecipeMainIngredientsTable.mainIngredient] = it.name
    }
}

internal fun JdbcTransaction.deleteCategories(recipeId: RecipeId) {
    MealRecipeMealTypesTable.deleteWhere { MealRecipeMealTypesTable.recipeId eq recipeId.value }
    MealRecipeMainIngredientsTable.deleteWhere { MealRecipeMainIngredientsTable.recipeId eq recipeId.value }
}

/** Ingredient names of all recipes in recipe order. */
internal fun ingredientNamesByRecipe(): Map<String, List<String>> =
    MealRecipeIngredientsTable
        .select(MealRecipeIngredientsTable.recipeId, MealRecipeIngredientsTable.name)
        .orderBy(MealRecipeIngredientsTable.position)
        .groupBy({ it[MealRecipeIngredientsTable.recipeId] }) { it[MealRecipeIngredientsTable.name] }

/** Last day up to [today] with an approved dish from the recipe, as main dish or course. ISO dates compare as text. */
internal fun lastPlannedDays(today: LocalDate): Map<String, LocalDate> {
    val served = (MealDishesTable.status eq DishStatus.APPROVED.name) and (MealDishesTable.mealDate lessEq today.toString())
    val mainDishes =
        MealDishesTable
            .select(MealDishesTable.recipeId, MealDishesTable.mealDate)
            .where { served and MealDishesTable.recipeId.isNotNull() }
            .map { it[MealDishesTable.recipeId] to it[MealDishesTable.mealDate] }
    val courses =
        MealDishCoursesTable
            .join(MealDishesTable, JoinType.INNER, MealDishCoursesTable.dishId, MealDishesTable.id)
            .select(MealDishCoursesTable.recipeId, MealDishesTable.mealDate)
            .where { served and MealDishCoursesTable.recipeId.isNotNull() }
            .map { it[MealDishCoursesTable.recipeId] to it[MealDishesTable.mealDate] }
    return (mainDishes + courses)
        .mapNotNull { (id, day) -> id?.let { it to day } }
        .groupBy({ it.first }) { it.second }
        .mapValues { (_, days) -> LocalDate.parse(days.max()) }
}
