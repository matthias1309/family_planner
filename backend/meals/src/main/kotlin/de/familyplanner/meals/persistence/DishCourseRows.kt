package de.familyplanner.meals.persistence

import de.familyplanner.meals.plan.CourseType
import de.familyplanner.meals.plan.Dish
import de.familyplanner.meals.plan.DishCourse
import de.familyplanner.meals.plan.Ingredient
import de.familyplanner.meals.plan.RecipeRef
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeImageId
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Courses by dish ID, in serving order, each with its recipe's current image. */
internal fun coursesOf(dishIds: List<String>): Map<String, List<DishCourse>> {
    if (dishIds.isEmpty()) return emptyMap()
    val rows = MealDishCoursesTable.selectAll().where { MealDishCoursesTable.dishId inList dishIds }.toList()
    if (rows.isEmpty()) return emptyMap()
    val images = recipeImageIds(rows.mapNotNull { it[MealDishCoursesTable.recipeId] })
    val ingredients = courseIngredientsOf(dishIds)
    return rows
        .groupBy({ it[MealDishCoursesTable.dishId] }) { row ->
            val key = row[MealDishCoursesTable.dishId] to row[MealDishCoursesTable.course]
            row.toCourse(ingredients[key].orEmpty(), images)
        }.mapValues { (_, courses) -> courses.sortedBy { it.type } }
}

internal fun JdbcTransaction.insertCourses(dish: Dish) {
    dish.courses.forEach { course ->
        MealDishCoursesTable.insert {
            it[dishId] = dish.id.value
            it[MealDishCoursesTable.course] = course.type.name
            it[name] = course.name
            it[recipeId] = course.recipe?.recipeId?.value
            it[servings] = course.recipe?.servings
        }
        MealDishCourseIngredientsTable.batchInsert(course.ingredients.withIndex()) { (index, ingredient) ->
            this[MealDishCourseIngredientsTable.dishId] = dish.id.value
            this[MealDishCourseIngredientsTable.course] = course.type.name
            this[MealDishCourseIngredientsTable.position] = index
            this[MealDishCourseIngredientsTable.name] = ingredient.name
            this[MealDishCourseIngredientsTable.quantity] = ingredient.quantity
            this[MealDishCourseIngredientsTable.unit] = ingredient.unit
        }
    }
}

internal fun JdbcTransaction.deleteCourses(dishIds: List<String>) {
    MealDishCourseIngredientsTable.deleteWhere { MealDishCourseIngredientsTable.dishId inList dishIds }
    MealDishCoursesTable.deleteWhere { MealDishCoursesTable.dishId inList dishIds }
}

private fun courseIngredientsOf(dishIds: List<String>): Map<Pair<String, String>, List<Ingredient>> =
    MealDishCourseIngredientsTable
        .selectAll()
        .where { MealDishCourseIngredientsTable.dishId inList dishIds }
        .orderBy(MealDishCourseIngredientsTable.position)
        .groupBy({ it[MealDishCourseIngredientsTable.dishId] to it[MealDishCourseIngredientsTable.course] }) {
            Ingredient(
                it[MealDishCourseIngredientsTable.name],
                it[MealDishCourseIngredientsTable.quantity],
                it[MealDishCourseIngredientsTable.unit],
            )
        }

private fun ResultRow.toCourse(
    ingredients: List<Ingredient>,
    recipeImages: Map<String, RecipeImageId>,
) = DishCourse(
    type = CourseType.valueOf(this[MealDishCoursesTable.course]),
    name = this[MealDishCoursesTable.name],
    ingredients = ingredients,
    recipe = toCourseRecipeRef(recipeImages),
)

/** Like the dish itself: after the recipe is deleted `recipe_id` is null and the reference is gone. */
private fun ResultRow.toCourseRecipeRef(recipeImages: Map<String, RecipeImageId>): RecipeRef? {
    val id = this[MealDishCoursesTable.recipeId] ?: return null
    val servings = this[MealDishCoursesTable.servings] ?: return null
    return RecipeRef(RecipeId(id), servings, recipeImages[id])
}
