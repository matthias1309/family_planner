package de.familyplanner.meals.persistence

import de.familyplanner.core.persistence.dbQuery
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeImage
import de.familyplanner.meals.recipe.RecipeImageId
import de.familyplanner.meals.recipe.RecipeImageOutcome
import de.familyplanner.meals.recipe.RecipeImageRepository
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.statements.api.ExposedBlob
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert
import java.time.Instant

class ExposedRecipeImageRepository(
    private val db: Database,
) : RecipeImageRepository {
    override suspend fun find(recipeId: RecipeId): RecipeImage? =
        dbQuery(db) {
            MealRecipeImagesTable
                .selectAll()
                .where { MealRecipeImagesTable.recipeId eq recipeId.value }
                .firstOrNull()
                ?.let {
                    RecipeImage(
                        recipeId = recipeId,
                        imageId = RecipeImageId(it[MealRecipeImagesTable.imageId]),
                        content = it[MealRecipeImagesTable.content].bytes,
                        updatedAt = Instant.ofEpochMilli(it[MealRecipeImagesTable.updatedAt]),
                    )
                }
        }

    override suspend fun save(image: RecipeImage): RecipeImageOutcome =
        dbQuery(db) {
            if (!recipeExists(image.recipeId)) return@dbQuery RecipeImageOutcome.RECIPE_NOT_FOUND
            MealRecipeImagesTable.upsert {
                it[recipeId] = image.recipeId.value
                it[imageId] = image.imageId.value
                it[content] = ExposedBlob(image.content)
                it[sizeBytes] = image.content.size
                it[updatedAt] = image.updatedAt.toEpochMilli()
            }
            RecipeImageOutcome.DONE
        }

    override suspend fun delete(recipeId: RecipeId): RecipeImageOutcome =
        dbQuery(db) {
            if (!recipeExists(recipeId)) return@dbQuery RecipeImageOutcome.RECIPE_NOT_FOUND
            MealRecipeImagesTable.deleteWhere { MealRecipeImagesTable.recipeId eq recipeId.value }
            RecipeImageOutcome.DONE
        }

    private fun JdbcTransaction.recipeExists(recipeId: RecipeId): Boolean =
        MealRecipesTable.selectAll().where { MealRecipesTable.id eq recipeId.value }.any()
}

/**
 * Image IDs by recipe ID for [recipeIds]; recipes without an image are missing.
 * Never selects the image content, so that lists and week plans do not load BLOBs.
 */
internal fun recipeImageIds(recipeIds: List<String>): Map<String, RecipeImageId> {
    if (recipeIds.isEmpty()) return emptyMap()
    return MealRecipeImagesTable
        .select(MealRecipeImagesTable.recipeId, MealRecipeImagesTable.imageId)
        .where { MealRecipeImagesTable.recipeId inList recipeIds }
        .associate { it[MealRecipeImagesTable.recipeId] to RecipeImageId(it[MealRecipeImagesTable.imageId]) }
}
