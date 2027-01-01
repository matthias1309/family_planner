package de.familyplanner.meals.persistence

import org.jetbrains.exposed.v1.core.Table

object MealRecipesTable : Table("meal_recipes") {
    val id = varchar("id", ID_LENGTH)
    val name = varchar("name", NAME_LENGTH)
    val nameKey = varchar("name_key", NAME_LENGTH)
    val servings = integer("servings")
    val sourceUrl = varchar("source_url", SOURCE_URL_LENGTH).nullable()
    val createdBy = varchar("created_by", ID_LENGTH)
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")
    val categorizedAt = long("categorized_at").nullable()
    val dietsConfirmedAt = long("diets_confirmed_at").nullable()

    override val primaryKey = PrimaryKey(id)
}

object MealRecipeMealTypesTable : Table("meal_recipe_meal_types") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val mealType = varchar("meal_type", CATEGORY_LENGTH)

    override val primaryKey = PrimaryKey(recipeId, mealType)
}

object MealRecipeMainIngredientsTable : Table("meal_recipe_main_ingredients") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val mainIngredient = varchar("main_ingredient", CATEGORY_LENGTH)

    override val primaryKey = PrimaryKey(recipeId, mainIngredient)
}

object MealRecipeDietsTable : Table("meal_recipe_diets") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val diet = varchar("diet", DIET_LENGTH)

    override val primaryKey = PrimaryKey(recipeId, diet)
}

object MealRecipeIngredientsTable : Table("meal_recipe_ingredients") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val position = integer("position")
    val name = varchar("name", INGREDIENT_LENGTH)
    val quantity = double("quantity").nullable()
    val unit = varchar("unit", UNIT_LENGTH).nullable()

    override val primaryKey = PrimaryKey(recipeId, position)
}

object MealRecipeStepsTable : Table("meal_recipe_steps") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val position = integer("position")
    val text = varchar("text", STEP_LENGTH)

    override val primaryKey = PrimaryKey(recipeId, position)
}

object MealRecipeNotesTable : Table("meal_recipe_notes") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val memberId = varchar("member_id", ID_LENGTH)
    val text = varchar("text", NOTE_LENGTH)
    val updatedAt = long("updated_at")

    override val primaryKey = PrimaryKey(recipeId, memberId)
}

object MealRecipeImagesTable : Table("meal_recipe_images") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val imageId = varchar("image_id", ID_LENGTH)
    val content = blob("content")
    val sizeBytes = integer("size_bytes")
    val updatedAt = long("updated_at")

    override val primaryKey = PrimaryKey(recipeId)
}

private const val ID_LENGTH = 36
private const val NAME_LENGTH = 60
private const val INGREDIENT_LENGTH = 80
private const val UNIT_LENGTH = 20
private const val STEP_LENGTH = 1000
private const val SOURCE_URL_LENGTH = 500
private const val NOTE_LENGTH = 500
private const val CATEGORY_LENGTH = 10
private const val DIET_LENGTH = 12
