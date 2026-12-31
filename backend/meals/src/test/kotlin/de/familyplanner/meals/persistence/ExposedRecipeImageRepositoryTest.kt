package de.familyplanner.meals.persistence

import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.ExposedMemberRepository
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import de.familyplanner.core.persistence.DatabaseFactory
import de.familyplanner.meals.fakes.jpeg
import de.familyplanner.meals.fakes.lines
import de.familyplanner.meals.plan.Dish
import de.familyplanner.meals.plan.DishId
import de.familyplanner.meals.plan.RecipeRef
import de.familyplanner.meals.recipe.Recipe
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeImage
import de.familyplanner.meals.recipe.RecipeImageId
import de.familyplanner.meals.recipe.RecipeImageOutcome
import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDate
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExposedRecipeImageRepositoryTest {
    @TempDir
    lateinit var dir: Path

    private val now = Instant.parse("2026-10-14T10:00:00Z")
    private lateinit var db: Database
    private lateinit var recipes: ExposedRecipeRepository
    private lateinit var images: ExposedRecipeImageRepository
    private lateinit var plans: ExposedMealPlanRepository
    private var parentId = MemberId("unset")
    private val recipeId = RecipeId("r1")

    @BeforeTest
    fun setUp() =
        runTest {
            db = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(now))
            parentId = ExposedMemberRepository(db).create(aMember(role = Role.PARENT)).id
            recipes = ExposedRecipeRepository(db)
            images = ExposedRecipeImageRepository(db)
            plans = ExposedMealPlanRepository(db)
            recipes.createIfNameFree(recipe(recipeId, "Carbonara"), now)
        }

    private fun recipe(
        id: RecipeId,
        name: String,
    ) = Recipe(id, name, 4, lines("Nudeln"), listOf("Kochen"), null, parentId)

    private fun image(
        imageId: String,
        marker: Byte = 0,
    ) = RecipeImage(recipeId, RecipeImageId(imageId), jpeg(marker = marker), now)

    private fun storedRows() = transaction(db) { MealRecipeImagesTable.selectAll().count() }

    @Test
    fun `REQ-MEAL-076 saved image is read back byte for byte`() =
        runTest {
            assertEquals(RecipeImageOutcome.DONE, images.save(image("i1", marker = 7)))

            val stored = images.find(recipeId)!!
            assertEquals(RecipeImageId("i1"), stored.imageId)
            assertEquals(now, stored.updatedAt)
            assertContentEquals(jpeg(marker = 7), stored.content)
        }

    @Test
    fun `REQ-MEAL-076 saving again replaces the single image`() =
        runTest {
            images.save(image("i1", marker = 1))
            images.save(image("i2", marker = 2))

            assertEquals(1, storedRows())
            assertEquals(RecipeImageId("i2"), images.find(recipeId)!!.imageId)
        }

    @Test
    fun `REQ-MEAL-076 unknown recipe is reported and nothing is stored`() =
        runTest {
            val missing = RecipeId("missing")

            val saved = images.save(RecipeImage(missing, RecipeImageId("i1"), jpeg(), now))

            assertEquals(RecipeImageOutcome.RECIPE_NOT_FOUND, saved)
            assertEquals(RecipeImageOutcome.RECIPE_NOT_FOUND, images.delete(missing))
            assertEquals(0, storedRows())
        }

    @Test
    fun `REQ-MEAL-076 delete is idempotent`() =
        runTest {
            images.save(image("i1"))

            assertEquals(RecipeImageOutcome.DONE, images.delete(recipeId))
            assertEquals(RecipeImageOutcome.DONE, images.delete(recipeId))
            assertNull(images.find(recipeId))
        }

    @Test
    fun `REQ-MEAL-076 deleting the recipe deletes its image`() =
        runTest {
            images.save(image("i1"))

            recipes.delete(recipeId)

            assertNull(images.find(recipeId))
            assertEquals(0, storedRows())
        }

    @Test
    fun `REQ-MEAL-076 updating the recipe keeps its image`() =
        runTest {
            images.save(image("i1"))

            recipes.updateIfNameFree(recipe(recipeId, "Carbonara Neu"), now.plusSeconds(60))

            assertEquals(RecipeImageId("i1"), recipes.findById(recipeId)!!.imageId)
        }

    @Test
    fun `REQ-MEAL-073 recipes and summaries carry the image id`() =
        runTest {
            val plain = RecipeId("r2")
            recipes.createIfNameFree(recipe(plain, "Suppe"), now)
            images.save(image("i1"))

            val summaries = recipes.findAllSummaries(LocalDate.parse("2026-10-14")).associate { it.id to it.imageId }

            assertEquals(mapOf(recipeId to RecipeImageId("i1"), plain to null), summaries)
            assertEquals(RecipeImageId("i1"), recipes.findById(recipeId)!!.imageId)
            assertNull(recipes.findById(plain)!!.imageId)
        }

    @Test
    fun `REQ-MEAL-073 planned dish shows the current image of its recipe`() =
        runTest {
            val date = LocalDate.parse("2026-10-19")
            val dish = Dish(DishId("d1"), date, parentId, "Carbonara", lines("Nudeln"), recipe = RecipeRef(recipeId, 4))
            plans.createIfDayFree(dish, now, null)
            assertNull(plans.findById(dish.id)!!.recipe!!.imageId)

            images.save(image("i1"))
            images.save(image("i2"))

            assertEquals(RecipeImageId("i2"), plans.findById(dish.id)!!.recipe!!.imageId)
            assertEquals(
                RecipeImageId("i2"),
                plans
                    .findBetween(date, date)
                    .single()
                    .recipe!!
                    .imageId,
            )
        }
}
