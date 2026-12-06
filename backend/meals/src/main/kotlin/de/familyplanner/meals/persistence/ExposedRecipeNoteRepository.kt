package de.familyplanner.meals.persistence

import de.familyplanner.core.member.MemberId
import de.familyplanner.core.persistence.dbQuery
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeNote
import de.familyplanner.meals.recipe.RecipeNoteOutcome
import de.familyplanner.meals.recipe.RecipeNoteRepository
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert
import java.time.Instant

class ExposedRecipeNoteRepository(
    private val db: Database,
) : RecipeNoteRepository {
    override suspend fun findByRecipe(recipeId: RecipeId): List<RecipeNote>? =
        dbQuery(db) {
            if (!recipeExists(recipeId)) return@dbQuery null
            MealRecipeNotesTable
                .selectAll()
                .where { MealRecipeNotesTable.recipeId eq recipeId.value }
                .map {
                    RecipeNote(
                        recipeId,
                        MemberId(it[MealRecipeNotesTable.memberId]),
                        it[MealRecipeNotesTable.text],
                        Instant.ofEpochMilli(it[MealRecipeNotesTable.updatedAt]),
                    )
                }
        }

    override suspend fun upsert(note: RecipeNote): RecipeNoteOutcome =
        dbQuery(db) {
            if (!recipeExists(note.recipeId)) return@dbQuery RecipeNoteOutcome.RECIPE_NOT_FOUND
            MealRecipeNotesTable.upsert {
                it[recipeId] = note.recipeId.value
                it[memberId] = note.author.value
                it[text] = note.text
                it[updatedAt] = note.updatedAt.toEpochMilli()
            }
            RecipeNoteOutcome.DONE
        }

    override suspend fun delete(
        recipeId: RecipeId,
        author: MemberId,
    ): RecipeNoteOutcome =
        dbQuery(db) {
            if (!recipeExists(recipeId)) return@dbQuery RecipeNoteOutcome.RECIPE_NOT_FOUND
            MealRecipeNotesTable.deleteWhere {
                (MealRecipeNotesTable.recipeId eq recipeId.value) and (MealRecipeNotesTable.memberId eq author.value)
            }
            RecipeNoteOutcome.DONE
        }

    private fun JdbcTransaction.recipeExists(recipeId: RecipeId): Boolean =
        MealRecipesTable.selectAll().where { MealRecipesTable.id eq recipeId.value }.any()
}
