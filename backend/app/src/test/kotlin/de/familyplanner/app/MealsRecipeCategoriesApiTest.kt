package de.familyplanner.app

import de.familyplanner.api.model.Recipe
import de.familyplanner.api.model.RecipeListResponse
import de.familyplanner.api.model.RecipeMainIngredient
import de.familyplanner.api.model.RecipeMealType
import de.familyplanner.api.model.RecipeResponse
import de.familyplanner.api.model.RecipeSummary
import io.ktor.client.HttpClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.io.TempDir
import java.net.URLEncoder
import java.nio.file.Path
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val RECIPES = "/api/v1/meals/recipes"
private const val SOUP_CATEGORIES = """"mealTypes":["MAIN","STARTER"],"mainIngredients":["VEGETABLES"]"""
private const val NULL_CATEGORIES = """"mealTypes":null,"mainIngredients":null"""
private const val DESSERT = """{"mealTypes":["DESSERT"],"mainIngredients":["DOUGH"]}"""

class MealsRecipeCategoriesApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    /** [categories] are extra JSON members; an older app sends none. */
    private fun recipeJson(
        name: String = "Lauchsuppe",
        ingredient: String = "Lauch",
        categories: String? = null,
    ): String {
        val extra = categories?.let { ",$it" }.orEmpty()
        return """{"name":"$name","servings":4,"ingredients":[{"name":"$ingredient"}],"steps":["Kochen"]$extra}"""
    }

    private suspend fun HttpResponse.recipe(): Recipe = checkNotNull(json.decodeFromString<RecipeResponse>(bodyAsText()).data)

    private suspend fun HttpClient.create(
        token: String,
        body: String = recipeJson(),
    ): String {
        val response = call(HttpMethod.Post, RECIPES, token, body)
        assertEquals(HttpStatusCode.Created, response.status)
        return response.recipe().id
    }

    private suspend fun HttpClient.read(
        token: String,
        id: String,
    ): Recipe = call(HttpMethod.Get, "$RECIPES/$id", token).recipe()

    private suspend fun HttpClient.summaries(
        token: String,
        query: String? = null,
    ): List<RecipeSummary> {
        val suffix = query?.let { "?query=" + URLEncoder.encode(it, Charsets.UTF_8) }.orEmpty()
        val response = call(HttpMethod.Get, RECIPES + suffix, token)
        assertEquals(HttpStatusCode.OK, response.status)
        return checkNotNull(json.decodeFromString<RecipeListResponse>(response.bodyAsText()).data)
    }

    private suspend fun HttpClient.saveCategories(
        token: String,
        id: String,
        body: String = DESSERT,
        invalidRequestExpected: Boolean = false,
    ): HttpStatusCode = call(HttpMethod.Put, "$RECIPES/$id/categories", token, body, invalidRequestExpected = invalidRequestExpected).status

    private suspend fun HttpClient.dishFromRecipe(
        family: Family,
        recipeId: String,
        date: String,
    ) {
        val body =
            """{"date":"$date","cookId":"${family.childId}","name":"Suppe","ingredients":[],""" +
                """"structuredIngredients":[{"name":"Lauch"}],"recipeId":"$recipeId","servings":4}"""
        assertEquals(HttpStatusCode.Created, call(HttpMethod.Post, "/api/v1/meals/dishes", family.parentToken, body).status)
    }

    @Test
    fun `REQ-MEAL-086 child reads categories in list and recipe`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.create(family.parentToken, recipeJson(categories = SOUP_CATEGORIES))

            val summary = client.summaries(family.childToken).single()
            val recipe = client.read(family.childToken, id)

            val mealTypes = listOf(RecipeMealType.STARTER, RecipeMealType.MAIN)
            assertEquals(mealTypes, summary.mealTypes)
            assertEquals(listOf(RecipeMainIngredient.VEGETABLES), summary.mainIngredients)
            assertEquals(true, summary.categorized)
            assertEquals(listOf("Lauch"), summary.ingredientNames)
            assertEquals(mealTypes, recipe.mealTypes)
            assertEquals(listOf(RecipeMainIngredient.VEGETABLES), recipe.mainIngredients)
        }

    @Test
    fun `REQ-MEAL-086 older app changing a recipe keeps its categories`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val token = family.parentToken
            val id = client.create(token, recipeJson(categories = SOUP_CATEGORIES))
            val before = client.summaries(token).single()

            val statuses =
                listOf(null, NULL_CATEGORIES).map {
                    client.call(HttpMethod.Put, "$RECIPES/$id", token, recipeJson(categories = it)).status
                }

            assertEquals(listOf(HttpStatusCode.OK), statuses.distinct())
            assertEquals(before, client.summaries(token).single())
        }

    @Test
    fun `REQ-MEAL-086 older app neither sets nor confirms categories`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val token = family.parentToken
            val id = client.create(token)
            val created = client.summaries(token).single()

            listOf(null, NULL_CATEGORIES).forEach {
                client.call(HttpMethod.Put, "$RECIPES/$id", token, recipeJson(categories = it))
            }
            val summary = client.summaries(token).single()

            assertEquals(false, created.categorized)
            assertEquals(false, summary.categorized)
            assertEquals(listOf(RecipeMealType.MAIN), summary.mealTypes)
            assertEquals(emptyList(), summary.mainIngredients)
        }

    @Test
    fun `REQ-MEAL-092 parent saves categories without touching the content`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.create(family.parentToken)
            val before = client.read(family.parentToken, id)

            val status = client.saveCategories(family.parentToken, id)

            val after = client.read(family.parentToken, id)
            assertEquals(HttpStatusCode.NoContent, status)
            assertEquals(listOf(RecipeMealType.DESSERT), after.mealTypes)
            assertEquals(listOf(RecipeMainIngredient.DOUGH), after.mainIngredients)
            assertEquals(before, after.copy(mealTypes = before.mealTypes, mainIngredients = before.mainIngredients))
            assertEquals(true, client.summaries(family.parentToken).single().categorized)
        }

    @Test
    fun `REQ-MEAL-092 child cannot save categories and unknown recipe is not found`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.create(family.parentToken)
            val unknown = UUID.randomUUID().toString()

            val child = client.saveCategories(family.childToken, id)
            val childInvalid = client.saveCategories(family.childToken, id, "{}", invalidRequestExpected = true)
            val missing = client.saveCategories(family.parentToken, unknown)

            assertEquals(listOf(HttpStatusCode.Forbidden), listOf(child, childInvalid).distinct())
            assertEquals(HttpStatusCode.NotFound, missing)
            assertEquals(false, client.summaries(family.parentToken).single().categorized)
        }

    @Test
    fun `REQ-MEAL-092 invalid categories return 400`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.create(family.parentToken)
            val bodies =
                listOf(
                    """{"mealTypes":[],"mainIngredients":[]}""",
                    """{"mealTypes":["MAIN"],"mainIngredients":["MEAT","FISH","PASTA"]}""",
                    """{"mealTypes":["SNACK"],"mainIngredients":[]}""",
                    """{"mealTypes":["MAIN"]}""",
                )

            val statuses = bodies.map { client.saveCategories(family.parentToken, id, it, invalidRequestExpected = true) }
            val unknownAndEmpty =
                client.saveCategories(
                    family.parentToken,
                    UUID.randomUUID().toString(),
                    bodies.first(),
                    invalidRequestExpected = true,
                )

            assertEquals(listOf(HttpStatusCode.BadRequest), (statuses + unknownAndEmpty).distinct())
        }

    @Test
    fun `REQ-MEAL-091 search finds an ingredient, name matches first`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            client.create(family.parentToken, recipeJson("Carbonara", ingredient = "Lauch"))
            client.create(family.parentToken, recipeJson("Lauchsuppe", ingredient = "Kartoffeln"))
            client.create(family.parentToken, recipeJson("Apfelkuchen", ingredient = "Apfel"))

            val found = client.summaries(family.childToken, "lauch")

            assertEquals(listOf("Lauchsuppe", "Carbonara"), found.map { it.name })
        }

    @Test
    fun `REQ-MEAL-090 list shows the last day up to today`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            client.makeChildCook(family)
            val eaten = client.create(family.parentToken, recipeJson("Lauchsuppe"))
            val planned = client.create(family.parentToken, recipeJson("Zwiebelsuppe"))
            client.dishFromRecipe(family, eaten, "2026-10-14")
            client.dishFromRecipe(family, planned, "2026-10-20")

            val days = client.summaries(family.childToken).associate { it.id to it.lastPlannedOn }

            assertEquals("2026-10-14", days[eaten])
            assertNull(days[planned])
        }
}
