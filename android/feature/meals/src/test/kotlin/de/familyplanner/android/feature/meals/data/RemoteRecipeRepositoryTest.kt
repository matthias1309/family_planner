package de.familyplanner.android.feature.meals.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.feature.meals.data.recipe.RemoteRecipeRepository
import de.familyplanner.android.feature.meals.domain.recipe.Diet
import de.familyplanner.android.feature.meals.domain.recipe.Ingredient
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.domain.recipe.RecipeCategories
import de.familyplanner.android.feature.meals.domain.recipe.RecipeDraft
import de.familyplanner.android.feature.meals.domain.recipe.RecipeNote
import de.familyplanner.api.client.MealsApi
import de.familyplanner.api.model.RecipeMealType
import de.familyplanner.api.model.SaveRecipeNoteRequest
import de.familyplanner.api.model.SaveRecipeRequest
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.decodeFromString
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import de.familyplanner.api.model.Ingredient as ApiIngredient

class RemoteRecipeRepositoryTest {
    private val json = createJson()
    private lateinit var server: MockWebServer
    private lateinit var repository: RemoteRecipeRepository

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val retrofit = createRetrofit(ServerConfig(server.url("/").toString()), OkHttpClient(), json)
        repository = RemoteRecipeRepository(retrofit.create(MealsApi::class.java), json)
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun enqueue(
        code: Int,
        body: String = "",
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .addHeader("Content-Type", "application/json")
            .build(),
    )

    private fun ok(data: String) = """{"success":true,"data":$data}"""

    private fun error(
        code: String,
        message: String,
    ) = """{"success":false,"error":{"code":"$code","message":"$message"}}"""

    private fun recipeJson(servings: Int = 4) =
        """{"id":"r-1","name":"Carbonara","servings":$servings,"ingredients":[{"name":"Spaghetti","quantity":500.0,"unit":"g"},""" +
            """{"name":"Salz"}],""" +
            """"steps":["Kochen."],"createdBy":"p-1","notes":[],"sourceUrl":"https://www.rewe.de/rezepte/x/"}"""

    private val draft =
        RecipeDraft("Curry", 4, listOf(Ingredient("Reis", 200.0, "g"), Ingredient("Salz")), listOf("Kochen."), null)

    @Test
    fun `REQ-MEAL-071 list maps image id`() =
        runTest {
            enqueue(200, ok("""[{"id":"r-1","name":"A","servings":4,"imageId":"img-1"},{"id":"r-2","name":"B","servings":2}]"""))

            val recipes = (repository.list() as ApiResult.Success).data

            assertEquals(listOf("img-1", null), recipes.map { it.imageId })
        }

    @Test
    fun `REQ-MEAL-072 recipe maps image id`() =
        runTest {
            enqueue(200, ok(recipeJson().replace("\"notes\":[]", "\"notes\":[],\"imageId\":\"img-1\"")))

            assertEquals("img-1", (repository.recipe("r-1") as ApiResult.Success).data.imageId)
        }

    @Test
    fun `REQ-MEAL-060 list maps summaries without query`() =
        runTest {
            enqueue(200, ok("""[{"id":"r-1","name":"Carbonara","servings":4},{"id":"r-2","name":"Quesadilla","servings":2}]"""))

            val recipes = (repository.list() as ApiResult.Success).data

            assertEquals(listOf("Carbonara", "Quesadilla"), recipes.map { it.name })
            assertEquals(listOf(4, 2), recipes.map { it.servings })
            val url = server.takeRequest().url
            assertEquals("/api/v1/meals/recipes", url.encodedPath)
            assertNull(url.encodedQuery)
        }

    @Test
    fun `REQ-MEAL-060 recipe maps ingredients steps and source`() =
        runTest {
            enqueue(200, ok(recipeJson()))

            val recipe = (repository.recipe("r-1") as ApiResult.Success).data

            assertEquals(listOf(Ingredient("Spaghetti", 500.0, "g"), Ingredient("Salz")), recipe.ingredients)
            assertEquals(listOf("Kochen."), recipe.steps)
            assertEquals("https://www.rewe.de/rezepte/x/", recipe.sourceUrl)
            assertEquals("/api/v1/meals/recipes/r-1", server.takeRequest().url.encodedPath)
        }

    @Test
    fun `REQ-MEAL-060 create posts structured ingredients and steps`() =
        runTest {
            enqueue(201, ok(recipeJson()))

            repository.create(draft)

            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/meals/recipes", request.url.encodedPath)
            val body = json.decodeFromString<SaveRecipeRequest>(request.body!!.utf8())
            assertEquals(
                SaveRecipeRequest(
                    name = "Curry",
                    servings = 4,
                    ingredients = listOf(ApiIngredient("Reis", 200.0, "g"), ApiIngredient("Salz")),
                    steps = listOf("Kochen."),
                    mealTypes = listOf(RecipeMealType.MAIN),
                    mainIngredients = emptyList(),
                    diets = emptyList(),
                ),
                body,
            )
        }

    @Test
    fun `REQ-MEAL-060 duplicate name maps conflict with server message`() =
        runTest {
            enqueue(409, error("CONFLICT", "Ein Rezept mit diesem Namen gibt es schon"))

            assertEquals(
                ApiResult.Failure(AppError.Conflict("Ein Rezept mit diesem Namen gibt es schon")),
                repository.create(draft),
            )
        }

    @Test
    fun `REQ-MEAL-060 child create receives forbidden`() =
        runTest {
            enqueue(403, error("FORBIDDEN", "Nur für Eltern."))

            assertEquals(ApiResult.Failure(AppError.Forbidden), repository.create(draft))
        }

    @Test
    fun `REQ-MEAL-060 update puts to recipe path`() =
        runTest {
            enqueue(200, ok(recipeJson()))

            repository.update("r-1", draft)

            val request = server.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals("/api/v1/meals/recipes/r-1", request.url.encodedPath)
        }

    @Test
    fun `REQ-MEAL-092 save categories puts both lists in enum order`() =
        runTest {
            enqueue(204)
            val categories =
                RecipeCategories(setOf(MealType.DESSERT, MealType.STARTER), setOf(MainIngredient.RICE, MainIngredient.PASTA))

            assertEquals(ApiResult.Success(Unit), repository.saveCategories("r-1", categories))

            val request = server.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals("/api/v1/meals/recipes/r-1/categories", request.url.encodedPath)
            assertEquals(
                """{"mealTypes":["STARTER","DESSERT"],"mainIngredients":["PASTA","RICE"],"diets":[]}""",
                request.body?.utf8(),
            )
        }

    @Test
    fun `REQ-MEAL-092 save categories sends an empty main ingredient list`() =
        runTest {
            enqueue(204)

            repository.saveCategories("r-1", RecipeCategories(setOf(MealType.DESSERT)))

            assertEquals("""{"mealTypes":["DESSERT"],"mainIngredients":[],"diets":[]}""", server.takeRequest().body?.utf8())
        }

    @Test
    fun `REQ-MEAL-060 delete accepts 204`() =
        runTest {
            enqueue(204)

            assertEquals(ApiResult.Success(Unit), repository.delete("r-1"))
            val request = server.takeRequest()
            assertEquals("DELETE", request.method)
            assertEquals("/api/v1/meals/recipes/r-1", request.url.encodedPath)
        }

    @Test
    fun `REQ-MEAL-060 unknown recipe maps not found`() =
        runTest {
            enqueue(404, error("NOT_FOUND", "Rezept nicht gefunden"))

            assertEquals(ApiResult.Failure(AppError.NotFound), repository.recipe("r-9"))
        }

    @Test
    fun `REQ-MEAL-060 recipe with zero servings is a server error`() =
        runTest {
            enqueue(200, ok(recipeJson(servings = 0)))

            assertEquals(ApiResult.Failure(AppError.Server), repository.recipe("r-1"))
        }

    @Test
    fun `REQ-MEAL-060 summary with zero servings is a server error`() =
        runTest {
            enqueue(200, ok("""[{"id":"r-1","name":"Carbonara","servings":0}]"""))

            assertEquals(ApiResult.Failure(AppError.Server), repository.list())
        }

    @Test
    fun `REQ-MEAL-060 network failure maps to Network`() =
        runTest {
            server.close()

            assertEquals(ApiResult.Failure(AppError.Network), repository.list())
        }

    // ---- Notizen ----

    private fun noteJson(
        memberId: String = "c-1",
        text: String = "Lauch waschen",
        at: String = "2026-12-02T10:00:00Z",
    ) = """{"memberId":"$memberId","text":"$text","updatedAt":"$at"}"""

    @Test
    fun `REQ-MEAL-064 recipe maps notes with author and time`() =
        runTest {
            enqueue(200, ok(recipeJson().replace(""""notes":[]""", """"notes":[${noteJson()}]""")))

            val recipe = (repository.recipe("r-1") as ApiResult.Success).data

            assertEquals(listOf(RecipeNote("c-1", "Lauch waschen", Instant.parse("2026-12-02T10:00:00Z"))), recipe.notes)
        }

    @Test
    fun `REQ-MEAL-064 note with unreadable time is a server error`() =
        runTest {
            enqueue(200, ok(recipeJson().replace(""""notes":[]""", """"notes":[${noteJson(at = "kaputt")}]""")))

            assertEquals(ApiResult.Failure(AppError.Server), repository.recipe("r-1"))
        }

    @Test
    fun `REQ-MEAL-065 save my note puts trimmed text to notes mine`() =
        runTest {
            enqueue(200, ok("""{"notes":[${noteJson(text = "Weniger Salz")}]}"""))

            val notes = (repository.saveMyNote("r-1", "Weniger Salz") as ApiResult.Success).data

            assertEquals(listOf("Weniger Salz"), notes.map { it.text })
            val request = server.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals("/api/v1/meals/recipes/r-1/notes/mine", request.url.encodedPath)
            assertEquals(SaveRecipeNoteRequest("Weniger Salz"), json.decodeFromString<SaveRecipeNoteRequest>(request.body!!.utf8()))
        }

    @Test
    fun `REQ-MEAL-066 delete my note calls notes mine and returns remaining notes`() =
        runTest {
            enqueue(200, ok("""{"notes":[${noteJson(memberId = "p-1")}]}"""))

            val notes = (repository.deleteMyNote("r-1") as ApiResult.Success).data

            assertEquals(listOf("p-1"), notes.map { it.memberId })
            val request = server.takeRequest()
            assertEquals("DELETE", request.method)
            assertEquals("/api/v1/meals/recipes/r-1/notes/mine", request.url.encodedPath)
        }

    @Test
    fun `REQ-MEAL-068 delete note of member calls notes memberId`() =
        runTest {
            enqueue(200, ok("""{"notes":[]}"""))

            repository.deleteNote("r-1", "c-1")

            val request = server.takeRequest()
            assertEquals("DELETE", request.method)
            assertEquals("/api/v1/meals/recipes/r-1/notes/c-1", request.url.encodedPath)
        }

    @Test
    fun `REQ-MEAL-067 forbidden delete maps to Forbidden error`() =
        runTest {
            enqueue(403, error("FORBIDDEN", "Nur Eltern"))

            assertEquals(ApiResult.Failure(AppError.Forbidden), repository.deleteNote("r-1", "c-1"))
        }

    @Test
    fun `REQ-MEAL-086 list maps categories, ingredient names and last day`() =
        runTest {
            val row =
                """{"id":"r-1","name":"A","servings":4,"mealTypes":["DESSERT"],"mainIngredients":["PASTA","RICE"],""" +
                    """"categorized":false,"ingredientNames":["Lauch"],"lastPlannedOn":"2026-12-01"}"""
            enqueue(200, ok("[$row]"))

            val recipe = (repository.list() as ApiResult.Success).data.single()

            val expected = RecipeCategories(setOf(MealType.DESSERT), setOf(MainIngredient.PASTA, MainIngredient.RICE))
            assertEquals(expected, recipe.categories)
            assertEquals(false, recipe.categorized)
            assertEquals(listOf("Lauch"), recipe.ingredientNames)
            assertEquals(LocalDate.parse("2026-12-01"), recipe.lastPlannedOn)
        }

    @Test
    fun `REQ-MEAL-086 older server without categories gives the defaults`() =
        runTest {
            enqueue(200, ok("""[{"id":"r-1","name":"A","servings":4}]"""))
            enqueue(200, ok(recipeJson()))

            val summary = (repository.list() as ApiResult.Success).data.single()
            val recipe = (repository.recipe("r-1") as ApiResult.Success).data

            assertEquals(RecipeCategories(), summary.categories)
            assertEquals(true, summary.categorized)
            assertNull(summary.lastPlannedOn)
            assertEquals(RecipeCategories(), recipe.categories)
        }

    @Test
    fun `REQ-MEAL-093 older server gives no diets and no open recipe`() =
        runTest {
            enqueue(200, ok("""[{"id":"r-1","name":"A","servings":4}]"""))

            val summary = (repository.list() as ApiResult.Success).data.single()

            assertEquals(emptySet(), summary.categories.diets)
            assertEquals(true, summary.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-093 list maps every diet and the missing confirmation`() =
        runTest {
            val row =
                """{"id":"r-1","name":"A","servings":4,"dietsConfirmed":false,""" +
                    """"diets":["VEGETARIAN","VEGAN","LACTOSE_FREE","GLUTEN_FREE"]}"""
            enqueue(200, ok("[$row]"))

            val summary = (repository.list() as ApiResult.Success).data.single()

            assertEquals(Diet.entries.toSet(), summary.categories.diets)
            assertEquals(false, summary.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-093 saving always sends the diets`() =
        runTest {
            enqueue(200, ok(recipeJson()))
            enqueue(204)
            val all = RecipeCategories(diets = Diet.entries.reversed().toSet())

            repository.update("r-1", draft)
            repository.saveCategories("r-1", all)

            val recipeBody = server.takeRequest().body!!.utf8()
            val categoriesBody = server.takeRequest().body!!.utf8()
            assertTrue(recipeBody.contains(""""diets":[]"""), recipeBody)
            val expected = """"diets":["VEGETARIAN","VEGAN","LACTOSE_FREE","GLUTEN_FREE"]"""
            assertTrue(categoriesBody.contains(expected), categoriesBody)
        }

    @Test
    fun `REQ-MEAL-090 unreadable last day is a server error`() =
        runTest {
            enqueue(200, ok("""[{"id":"r-1","name":"A","servings":4,"lastPlannedOn":"gestern"}]"""))

            assertEquals(AppError.Server, (repository.list() as ApiResult.Failure).error)
        }

    @Test
    fun `REQ-MEAL-086 saving always sends both category lists`() =
        runTest {
            enqueue(200, ok(recipeJson()))
            val categories = RecipeCategories(setOf(MealType.DESSERT, MealType.STARTER))

            repository.update("r-1", draft.copy(categories = categories))

            val body = server.takeRequest().body!!.utf8()
            assertTrue(body.contains(""""mealTypes":["STARTER","DESSERT"]"""), body)
            assertTrue(body.contains(""""mainIngredients":[]"""), body)
        }
}
