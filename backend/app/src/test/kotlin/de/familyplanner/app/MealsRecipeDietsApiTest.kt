package de.familyplanner.app

import de.familyplanner.api.model.Recipe
import de.familyplanner.api.model.RecipeDiet
import de.familyplanner.api.model.RecipeListResponse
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
import java.nio.file.Path
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

private const val RECIPES = "/api/v1/meals/recipes"
private const val CATEGORIES_WITHOUT_DIETS = """"mealTypes":["MAIN"],"mainIngredients":["VEGETABLES"]"""
private const val MEAT_WITHOUT_DIETS = """{"mealTypes":["MAIN"],"mainIngredients":["MEAT"]}"""
private const val MEAT_AND_VEGETARIAN = """{"mealTypes":["MAIN"],"mainIngredients":["MEAT"],"diets":["VEGETARIAN"]}"""

private val VEGAN_DIETS = listOf(RecipeDiet.VEGETARIAN, RecipeDiet.VEGAN, RecipeDiet.LACTOSE_FREE)

class MealsRecipeDietsApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    /** [members] are extra JSON members; an older app sends no `diets`. */
    private fun recipeJson(members: String? = null): String {
        val extra = members?.let { ",$it" }.orEmpty()
        return """{"name":"Lauchsuppe","servings":4,"ingredients":[{"name":"Lauch"}],"steps":["Kochen"]$extra}"""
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

    private suspend fun HttpClient.summary(token: String): RecipeSummary {
        val response = call(HttpMethod.Get, RECIPES, token)
        assertEquals(HttpStatusCode.OK, response.status)
        return checkNotNull(json.decodeFromString<RecipeListResponse>(response.bodyAsText()).data).single()
    }

    private suspend fun HttpClient.saveCategories(
        token: String,
        id: String,
        body: String,
        invalidRequestExpected: Boolean = false,
    ): HttpStatusCode = call(HttpMethod.Put, "$RECIPES/$id/categories", token, body, invalidRequestExpected = invalidRequestExpected).status

    @Test
    fun `REQ-MEAL-093 child reads completed diets in list and recipe`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.create(family.parentToken, recipeJson(""""diets":["VEGAN"]"""))

            val summary = client.summary(family.childToken)
            val recipe = client.read(family.childToken, id)

            assertEquals(VEGAN_DIETS, summary.diets)
            assertEquals(true, summary.dietsConfirmed)
            assertEquals(false, summary.categorized)
            assertEquals(VEGAN_DIETS, recipe.diets)
        }

    @Test
    fun `REQ-MEAL-093 older app changing a recipe keeps its diets`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val token = family.parentToken
            val id = client.create(token, recipeJson("""$CATEGORIES_WITHOUT_DIETS,"diets":["VEGAN"]"""))
            val before = client.summary(token)
            assertEquals(VEGAN_DIETS, before.diets)
            assertEquals(true, before.dietsConfirmed)

            val updates =
                listOf(CATEGORIES_WITHOUT_DIETS, """$CATEGORIES_WITHOUT_DIETS,"diets":null""").map {
                    client.call(HttpMethod.Put, "$RECIPES/$id", token, recipeJson(it)).status
                }
            val saves =
                listOf("{$CATEGORIES_WITHOUT_DIETS}", """{$CATEGORIES_WITHOUT_DIETS,"diets":null}""").map {
                    client.saveCategories(token, id, it)
                }

            assertEquals(listOf(HttpStatusCode.OK), updates.distinct())
            assertEquals(listOf(HttpStatusCode.NoContent), saves.distinct())
            assertEquals(before, client.summary(token))
        }

    @Test
    fun `REQ-MEAL-095 parent saves and clears diets with the categories`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val token = family.parentToken
            val id = client.create(token)

            val clearedFirst = client.saveCategories(token, id, """{$CATEGORIES_WITHOUT_DIETS,"diets":[]}""")
            val unchecked = client.summary(token)
            val saved = client.saveCategories(token, id, """{$CATEGORIES_WITHOUT_DIETS,"diets":["GLUTEN_FREE"]}""")
            val glutenFree = client.summary(token)
            val cleared = client.saveCategories(token, id, """{$CATEGORIES_WITHOUT_DIETS,"diets":[]}""")
            val empty = client.summary(token)

            assertEquals(listOf(HttpStatusCode.NoContent), listOf(clearedFirst, saved, cleared).distinct())
            assertEquals(emptyList(), unchecked.diets)
            assertEquals(true, unchecked.dietsConfirmed)
            assertEquals(listOf(RecipeDiet.GLUTEN_FREE), glutenFree.diets)
            assertEquals(true, glutenFree.dietsConfirmed)
            assertEquals(emptyList(), empty.diets)
            assertEquals(true, empty.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-095 older app neither sets nor confirms diets`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val token = family.parentToken
            val id = client.create(token, recipeJson(CATEGORIES_WITHOUT_DIETS))

            client.saveCategories(token, id, "{$CATEGORIES_WITHOUT_DIETS}")
            val summary = client.summary(token)

            assertEquals(true, summary.categorized)
            assertEquals(false, summary.dietsConfirmed)
            assertEquals(emptyList(), summary.diets)
        }

    @Test
    fun `REQ-MEAL-093 older app choosing meat discards diets and confirmation`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val token = family.parentToken
            val id = client.create(token, recipeJson("""$CATEGORIES_WITHOUT_DIETS,"diets":["VEGETARIAN"]"""))

            val status = client.saveCategories(token, id, MEAT_WITHOUT_DIETS)
            val summary = client.summary(token)

            assertEquals(HttpStatusCode.NoContent, status)
            assertEquals(emptyList(), summary.diets)
            assertEquals(false, summary.dietsConfirmed)
            assertEquals(true, summary.categorized)
        }

    @Test
    fun `REQ-MEAL-093 older app changing a vegetarian recipe to meat reopens its diets`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val token = family.parentToken
            val id = client.create(token, recipeJson("""$CATEGORIES_WITHOUT_DIETS,"diets":["VEGETARIAN"]"""))
            val meat = recipeJson(""""mealTypes":["MAIN"],"mainIngredients":["MEAT"]""")

            val status = client.call(HttpMethod.Put, "$RECIPES/$id", token, meat).status
            val summary = client.summary(token)

            assertEquals(HttpStatusCode.OK, status)
            assertEquals(emptyList(), summary.diets)
            assertEquals(false, summary.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-093 vegetarian with meat is rejected`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val token = family.parentToken
            val id = client.create(token)

            val known = client.saveCategories(token, id, MEAT_AND_VEGETARIAN)
            val unknown = client.saveCategories(token, UUID.randomUUID().toString(), MEAT_AND_VEGETARIAN)

            assertEquals(listOf(HttpStatusCode.BadRequest), listOf(known, unknown).distinct())
            assertEquals(false, client.summary(token).dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-093 unknown diet is invalid and a child cannot save diets`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.create(family.parentToken)
            val unknownDiet = """{$CATEGORIES_WITHOUT_DIETS,"diets":["LOW_CARB"]}"""
            val glutenFree = """{$CATEGORIES_WITHOUT_DIETS,"diets":["GLUTEN_FREE"]}"""

            val invalid = client.saveCategories(family.parentToken, id, unknownDiet, invalidRequestExpected = true)
            val child = client.saveCategories(family.childToken, id, glutenFree)

            assertEquals(HttpStatusCode.BadRequest, invalid)
            assertEquals(HttpStatusCode.Forbidden, child)
            assertEquals(false, client.summary(family.parentToken).dietsConfirmed)
        }
}
