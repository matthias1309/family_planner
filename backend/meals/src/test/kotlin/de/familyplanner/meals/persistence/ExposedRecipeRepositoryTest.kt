package de.familyplanner.meals.persistence

import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.ExposedMemberRepository
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import de.familyplanner.core.persistence.DatabaseFactory
import de.familyplanner.meals.fakes.lines
import de.familyplanner.meals.plan.CourseType
import de.familyplanner.meals.plan.Dish
import de.familyplanner.meals.plan.DishCourse
import de.familyplanner.meals.plan.DishId
import de.familyplanner.meals.plan.DishStatus
import de.familyplanner.meals.plan.Ingredient
import de.familyplanner.meals.plan.RecipeRef
import de.familyplanner.meals.recipe.Diet
import de.familyplanner.meals.recipe.MainIngredient
import de.familyplanner.meals.recipe.MealType
import de.familyplanner.meals.recipe.Recipe
import de.familyplanner.meals.recipe.RecipeCategories
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeSaveOutcome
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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExposedRecipeRepositoryTest {
    @TempDir
    lateinit var dir: Path

    private val now = Instant.parse("2026-10-14T10:00:00Z")
    private lateinit var db: Database
    private lateinit var repository: ExposedRecipeRepository
    private var parentId = MemberId("unset")
    private val today = LocalDate.parse("2026-10-14")
    private val categories = RecipeCategories(listOf(MealType.STARTER, MealType.MAIN), listOf(MainIngredient.PASTA), confirmed = true)

    @BeforeTest
    fun setUp() =
        runTest {
            db = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(now))
            parentId = ExposedMemberRepository(db).create(aMember(role = Role.PARENT)).id
            repository = ExposedRecipeRepository(db)
        }

    private fun recipe(
        id: String,
        name: String = "Carbonara",
        ingredients: List<Ingredient> =
            listOf(Ingredient("Spaghetti", 500.0, "g"), Ingredient("Salz"), Ingredient("Lauch", 2.5, "Stange(n)")),
    ) = Recipe(RecipeId(id), name, 4, ingredients, listOf("Kochen", "Mischen"), "https://www.rewe.de/rezepte/x/", parentId)

    @Test
    fun `REQ-MEAL-060 recipe roundtrip keeps ingredient and step order`() =
        runTest {
            // Arrange
            val recipe = recipe("r1")

            // Act
            val outcome = repository.createIfNameFree(recipe, now)

            // Assert
            assertEquals(RecipeSaveOutcome.SAVED, outcome)
            assertEquals(recipe, repository.findById(RecipeId("r1")))
            assertTrue(repository.exists(RecipeId("r1")))
            assertEquals(listOf("Carbonara"), repository.findAllSummaries(today).map { it.name })
        }

    @Test
    fun `REQ-MEAL-060 name taken ignoring case`() =
        runTest {
            // Arrange
            repository.createIfNameFree(recipe("r1", "Äpfel"), now)
            repository.createIfNameFree(recipe("r2", "Suppe"), now)

            // Act
            val duplicate = repository.createIfNameFree(recipe("r3", "äPFEL"), now)
            val rename = repository.updateIfNameFree(recipe("r2", "ÄPFEL"), now)
            val own = repository.updateIfNameFree(recipe("r1", "Äpfel", ingredients = lines("Apfel")), now)

            // Assert
            assertEquals(RecipeSaveOutcome.NAME_TAKEN, duplicate)
            assertEquals(RecipeSaveOutcome.NAME_TAKEN, rename)
            assertEquals(RecipeSaveOutcome.SAVED, own)
            assertEquals(lines("Apfel"), repository.findById(RecipeId("r1"))?.ingredients)
        }

    @Test
    fun `REQ-MEAL-060 update of unknown recipe is not found`() =
        runTest {
            assertEquals(RecipeSaveOutcome.NOT_FOUND, repository.updateIfNameFree(recipe("nope"), now))
            assertFalse(repository.delete(RecipeId("nope")))
        }

    @Test
    fun `REQ-MEAL-060 deleting recipe clears reference on dishes`() =
        runTest {
            // Arrange
            repository.createIfNameFree(recipe("r1"), now)
            val dishRepository = ExposedMealPlanRepository(db)
            val ingredients = lines("Nudeln", "Salz")
            val dish =
                Dish(DishId("d1"), LocalDate.parse("2026-10-20"), parentId, "Carbonara", ingredients, recipe = RecipeRef(RecipeId("r1"), 5))
            dishRepository.createIfDayFree(dish, now)

            // Act
            val deleted = repository.delete(RecipeId("r1"))

            // Assert
            val kept = dishRepository.findById(DishId("d1"))
            assertTrue(deleted)
            assertNull(repository.findById(RecipeId("r1")))
            assertNull(kept?.recipe)
            assertEquals(ingredients, kept?.ingredients)
        }

    @Test
    fun `REQ-MEAL-084 deleting the recipe keeps course name and ingredients`() =
        runTest {
            // Arrange
            repository.createIfNameFree(recipe("r1"), now)
            val dishRepository = ExposedMealPlanRepository(db)
            val course = DishCourse(CourseType.DESSERT, "Apfelringe", lines("Apfel"), RecipeRef(RecipeId("r1"), 3))
            val date = LocalDate.parse("2026-10-20")
            val dish = Dish(DishId("d1"), date, parentId, "Suppe", lines("Lauch"), courses = listOf(course))
            dishRepository.createIfDayFree(dish, now)

            // Act
            repository.delete(RecipeId("r1"))

            // Assert
            assertEquals(listOf(course.copy(recipe = null)), dishRepository.findById(DishId("d1"))?.courses)
        }

    private suspend fun summary(id: String) = repository.findAllSummaries(today).single { it.id == RecipeId(id) }

    private suspend fun plan(
        dishId: String,
        date: String,
        mainRecipe: String? = null,
        courseRecipe: String? = null,
        status: DishStatus = DishStatus.APPROVED,
    ) {
        val courses =
            listOfNotNull(courseRecipe).map {
                DishCourse(CourseType.DESSERT, "Nachtisch", lines("Apfel"), RecipeRef(RecipeId(it), 4))
            }
        val dish =
            Dish(
                DishId(dishId),
                LocalDate.parse(date),
                parentId,
                "Gericht",
                lines("Nudeln"),
                status = status,
                recipe = mainRecipe?.let { RecipeRef(RecipeId(it), 4) },
                courses = courses,
            )
        ExposedMealPlanRepository(db).createIfDayFree(dish, now)
    }

    @Test
    fun `REQ-MEAL-086 categories roundtrip and are replaced on update`() =
        runTest {
            // Arrange
            val recipe = recipe("r1").copy(categories = categories)
            repository.createIfNameFree(recipe, now)

            // Act
            val stored = repository.findById(RecipeId("r1"))
            val listed = summary("r1")
            val replacement = RecipeCategories(listOf(MealType.DESSERT), emptyList(), confirmed = true)
            repository.updateIfNameFree(recipe.copy(categories = replacement), now)

            // Assert
            assertEquals(recipe, stored)
            assertEquals(categories, listed.categories)
            assertEquals(listOf("Spaghetti", "Salz", "Lauch"), listed.ingredientNames)
            assertEquals(replacement, repository.findById(RecipeId("r1"))?.categories)
        }

    @Test
    fun `REQ-MEAL-086 saving categories replaces them and confirms`() =
        runTest {
            repository.createIfNameFree(recipe("r1"), now)
            val unconfirmed = summary("r1").categories

            val saved = repository.saveCategories(RecipeId("r1"), now) { categories }
            val unknown = repository.saveCategories(RecipeId("nope"), now) { categories }

            assertFalse(unconfirmed.confirmed)
            assertTrue(saved)
            assertFalse(unknown)
            assertEquals(categories, repository.findById(RecipeId("r1"))?.categories)
        }

    @Test
    fun `REQ-MEAL-086 deleting a recipe removes its categories`() =
        runTest {
            repository.createIfNameFree(recipe("r1").copy(categories = categories), now)

            repository.delete(RecipeId("r1"))

            val left =
                transaction(db) {
                    MealRecipeMealTypesTable.selectAll().count() + MealRecipeMainIngredientsTable.selectAll().count()
                }
            assertEquals(0L, left)
        }

    private val allDiets = RecipeCategories(confirmed = true, diets = Diet.entries.toList(), dietsConfirmed = true)

    @Test
    fun `REQ-MEAL-093 diets roundtrip and are replaced`() =
        runTest {
            // Arrange
            val recipe = recipe("r1").copy(categories = allDiets)
            repository.createIfNameFree(recipe, now)

            // Act
            val stored = repository.findById(RecipeId("r1"))
            val listed = summary("r1")
            val replacement = allDiets.copy(diets = listOf(Diet.GLUTEN_FREE))
            repository.updateIfNameFree(recipe.copy(categories = replacement), now)

            // Assert
            assertEquals(recipe, stored)
            assertEquals(allDiets, listed.categories)
            assertEquals(replacement, repository.findById(RecipeId("r1"))?.categories)
        }

    @Test
    fun `REQ-MEAL-093 saving categories changes what is stored`() =
        runTest {
            repository.createIfNameFree(recipe("r1").copy(categories = allDiets), now)
            var seen: RecipeCategories? = null

            repository.saveCategories(RecipeId("r1"), now) {
                seen = it
                it.copy(diets = emptyList())
            }

            assertEquals(allDiets, seen)
            assertEquals(allDiets.copy(diets = emptyList()), repository.findById(RecipeId("r1"))?.categories)
        }

    @Test
    fun `REQ-MEAL-093 discarded diets are open again in the database`() =
        runTest {
            val recipe = recipe("r1").copy(categories = allDiets)
            repository.createIfNameFree(recipe, now)

            repository.updateIfNameFree(recipe.copy(categories = RecipeCategories(confirmed = true)), now)

            val categories = summary("r1").categories
            assertFalse(categories.dietsConfirmed)
            assertEquals(emptyList(), categories.diets)
        }

    @Test
    fun `REQ-MEAL-093 deleting a recipe removes its diets`() =
        runTest {
            repository.createIfNameFree(recipe("r1").copy(categories = allDiets), now)

            repository.delete(RecipeId("r1"))

            assertEquals(0L, transaction(db) { MealRecipeDietsTable.selectAll().count() })
        }

    @Test
    fun `REQ-MEAL-090 empty recipe list is empty`() =
        runTest {
            assertEquals(emptyList(), repository.findAllSummaries(today))
        }

    @Test
    fun `REQ-MEAL-090 last day counts approved dishes and courses up to today`() =
        runTest {
            // Arrange
            listOf("r1", "r2", "r3").forEach { repository.createIfNameFree(recipe(it, it), now) }
            plan("d1", "2026-10-01", mainRecipe = "r1")
            plan("d2", "2026-10-05", courseRecipe = "r1")
            plan("d3", "2026-10-08", mainRecipe = "r2", courseRecipe = "r2")

            // Act + Assert
            assertEquals(LocalDate.parse("2026-10-05"), summary("r1").lastPlannedOn)
            assertEquals(LocalDate.parse("2026-10-08"), summary("r2").lastPlannedOn)
            assertNull(summary("r3").lastPlannedOn)
        }

    @Test
    fun `REQ-MEAL-090 future, submitted and rejected dishes do not count`() =
        runTest {
            repository.createIfNameFree(recipe("r1"), now)
            plan("d1", "2026-10-15", mainRecipe = "r1")
            plan("d2", "2026-10-16", courseRecipe = "r1")
            plan("d3", "2026-10-12", mainRecipe = "r1", status = DishStatus.SUBMITTED)
            plan("d4", "2026-10-13", courseRecipe = "r1", status = DishStatus.REJECTED)

            assertNull(summary("r1").lastPlannedOn)
        }

    @Test
    fun `REQ-MEAL-090 dish of today counts`() =
        runTest {
            repository.createIfNameFree(recipe("r1"), now)
            plan("d1", "2026-10-14", mainRecipe = "r1")

            assertEquals(today, summary("r1").lastPlannedOn)
        }
}
