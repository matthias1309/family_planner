package de.familyplanner.meals.persistence

import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.ExposedMemberRepository
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import de.familyplanner.core.persistence.DatabaseFactory
import de.familyplanner.meals.fakes.lines
import de.familyplanner.meals.recipe.Recipe
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeNote
import de.familyplanner.meals.recipe.RecipeNoteOutcome
import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.jdbc.Database
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExposedRecipeNoteRepositoryTest {
    @TempDir
    lateinit var dir: Path

    private val now = Instant.parse("2026-10-14T10:00:00Z")
    private lateinit var recipes: ExposedRecipeRepository
    private lateinit var notes: ExposedRecipeNoteRepository
    private var parentId = MemberId("unset")
    private var childId = MemberId("unset")
    private val recipeId = RecipeId("r1")

    @BeforeTest
    fun setUp() =
        runTest {
            val db: Database = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(now))
            val members = ExposedMemberRepository(db)
            parentId = members.create(aMember(role = Role.PARENT)).id
            childId = members.create(aMember(role = Role.CHILD)).id
            recipes = ExposedRecipeRepository(db)
            notes = ExposedRecipeNoteRepository(db)
            recipes.createIfNameFree(recipe("Carbonara"), now)
        }

    private fun recipe(name: String) = Recipe(recipeId, name, 4, lines("Nudeln"), listOf("Kochen"), null, parentId)

    private fun note(
        author: MemberId,
        text: String,
    ) = RecipeNote(recipeId, author, text, now)

    @Test
    fun `REQ-MEAL-065 upsert creates and then replaces the member's single note`() =
        runTest {
            // Act
            notes.upsert(note(childId, "alt"))
            notes.upsert(note(childId, "neu").copy(updatedAt = now.plusSeconds(60)))

            // Assert
            val stored = notes.findByRecipe(recipeId)!!.single()
            assertEquals("neu", stored.text)
            assertEquals(now.plusSeconds(60), stored.updatedAt)
        }

    @Test
    fun `REQ-MEAL-064 notes of several members are read back`() =
        runTest {
            notes.upsert(note(childId, "Kind"))
            notes.upsert(note(parentId, "Eltern"))

            assertEquals(setOf(childId, parentId), notes.findByRecipe(recipeId)!!.map { it.author }.toSet())
        }

    @Test
    fun `REQ-MEAL-064 unknown recipe has no note list`() =
        runTest {
            assertNull(notes.findByRecipe(RecipeId("missing")))
        }

    @Test
    fun `REQ-MEAL-065 upsert on unknown recipe reports RECIPE_NOT_FOUND`() =
        runTest {
            val outcome = notes.upsert(RecipeNote(RecipeId("missing"), childId, "x", now))

            assertEquals(RecipeNoteOutcome.RECIPE_NOT_FOUND, outcome)
        }

    @Test
    fun `REQ-MEAL-066 delete is idempotent`() =
        runTest {
            notes.upsert(note(childId, "x"))

            assertEquals(RecipeNoteOutcome.DONE, notes.delete(recipeId, childId))
            assertEquals(RecipeNoteOutcome.DONE, notes.delete(recipeId, childId))
            assertTrue(notes.findByRecipe(recipeId)!!.isEmpty())
            assertEquals(RecipeNoteOutcome.RECIPE_NOT_FOUND, notes.delete(RecipeId("missing"), childId))
        }

    @Test
    fun `REQ-MEAL-069 deleting the recipe deletes its notes`() =
        runTest {
            notes.upsert(note(childId, "x"))

            recipes.delete(recipeId)

            assertNull(notes.findByRecipe(recipeId))
            assertEquals(RecipeNoteOutcome.RECIPE_NOT_FOUND, notes.upsert(note(childId, "y")))
        }

    @Test
    fun `REQ-MEAL-069 updating the recipe keeps its notes`() =
        runTest {
            notes.upsert(note(childId, "x"))

            recipes.updateIfNameFree(recipe("Carbonara Neu"), now.plusSeconds(60))

            assertEquals(listOf("x"), notes.findByRecipe(recipeId)!!.map { it.text })
        }
}
