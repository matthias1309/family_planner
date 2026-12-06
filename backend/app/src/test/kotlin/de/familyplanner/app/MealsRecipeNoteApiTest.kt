package de.familyplanner.app

import de.familyplanner.api.model.Recipe
import de.familyplanner.api.model.RecipeNote
import de.familyplanner.api.model.RecipeNotesResponse
import de.familyplanner.api.model.RecipeResponse
import io.ktor.client.HttpClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val RECIPES = "/api/v1/meals/recipes"
private const val RECIPE_BODY =
    """{"name":"Carbonara","servings":4,"ingredients":[{"name":"Spaghetti","quantity":500.0,"unit":"g"}],"steps":["Kochen"]}"""

class MealsRecipeNoteApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    private fun noteBody(text: String) = """{"text":"$text"}"""

    private suspend fun HttpClient.createRecipeId(token: String): String {
        val response = call(HttpMethod.Post, RECIPES, token, RECIPE_BODY)
        assertEquals(HttpStatusCode.Created, response.status)
        return response.recipe().id
    }

    private suspend fun HttpResponse.recipe(): Recipe = checkNotNull(json.decodeFromString<RecipeResponse>(bodyAsText()).data)

    private suspend fun HttpResponse.notes(): List<RecipeNote> =
        checkNotNull(json.decodeFromString<RecipeNotesResponse>(bodyAsText()).data).notes

    private suspend fun HttpClient.saveNote(
        token: String,
        recipeId: String,
        text: String,
    ) = call(HttpMethod.Put, "$RECIPES/$recipeId/notes/mine", token, noteBody(text))

    @Test
    fun `REQ-MEAL-064 everyone sees notes of all members in the recipe`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            client.saveNote(family.parentToken, id, "Eltern")
            client.saveNote(family.childToken, id, "Kind")

            val detail = client.call(HttpMethod.Get, "$RECIPES/$id", family.childToken).recipe()

            assertEquals(setOf(family.childId, client.memberIdOf(family.parentToken)), detail.notes.map { it.memberId }.toSet())
            assertEquals(setOf("Eltern", "Kind"), detail.notes.map { it.text }.toSet())
        }

    @Test
    fun `REQ-MEAL-064 new recipe has no notes`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()

            val created = client.call(HttpMethod.Post, RECIPES, family.parentToken, RECIPE_BODY).recipe()

            assertTrue(created.notes.isEmpty())
        }

    @Test
    fun `REQ-MEAL-065 child writes and overwrites own note`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)

            client.saveNote(family.childToken, id, "alt")
            val response = client.saveNote(family.childToken, id, "neu")

            val notes = response.notes()
            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(listOf("neu"), notes.map { it.text })
            assertEquals(family.childId, notes.single().memberId)
        }

    @Test
    fun `REQ-MEAL-065 empty or too long note is rejected`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)

            val blank = client.saveNote(family.childToken, id, "   ")
            val tooLong =
                client.call(
                    HttpMethod.Put,
                    "$RECIPES/$id/notes/mine",
                    family.childToken,
                    noteBody("x".repeat(501)),
                    invalidRequestExpected = true,
                )

            assertEquals(HttpStatusCode.BadRequest, blank.status)
            assertEquals(HttpStatusCode.BadRequest, tooLong.status)
        }

    @Test
    fun `REQ-MEAL-065 note on unknown recipe returns 404`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()

            val response = client.saveNote(family.childToken, "00000000-0000-4000-8000-000000000000", "x")

            assertEquals(HttpStatusCode.NotFound, response.status)
        }

    @Test
    fun `REQ-MEAL-066 member deletes own note twice without error`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            client.saveNote(family.childToken, id, "x")

            val first = client.call(HttpMethod.Delete, "$RECIPES/$id/notes/mine", family.childToken)
            val second = client.call(HttpMethod.Delete, "$RECIPES/$id/notes/mine", family.childToken)

            assertEquals(HttpStatusCode.OK, first.status)
            assertEquals(HttpStatusCode.OK, second.status)
            assertTrue(second.notes().isEmpty())
        }

    @Test
    fun `REQ-MEAL-067 child cannot delete parent's note`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            val parentId = client.memberIdOf(family.parentToken)
            client.saveNote(family.parentToken, id, "Eltern")

            val response = client.call(HttpMethod.Delete, "$RECIPES/$id/notes/$parentId", family.childToken)

            val detail = client.call(HttpMethod.Get, "$RECIPES/$id", family.childToken).recipe()
            assertEquals(HttpStatusCode.Forbidden, response.status)
            assertEquals(1, detail.notes.size)
        }

    @Test
    fun `REQ-MEAL-067 written note always belongs to the token's member`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            val parentId = client.memberIdOf(family.parentToken)

            val response =
                client.call(
                    HttpMethod.Put,
                    "$RECIPES/$id/notes/mine",
                    family.childToken,
                    """{"text":"x","memberId":"$parentId"}""",
                    invalidRequestExpected = true,
                )

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(family.childId, response.notes().single().memberId)
        }

    @Test
    fun `REQ-MEAL-068 parent deletes a child's note`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            client.saveNote(family.childToken, id, "Kind")

            val response = client.call(HttpMethod.Delete, "$RECIPES/$id/notes/${family.childId}", family.parentToken)

            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(response.notes().isEmpty())
        }

    @Test
    fun `REQ-MEAL-069 updating the recipe keeps notes, deleting it removes them`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            client.saveNote(family.childToken, id, "Kind")

            val updated = client.call(HttpMethod.Put, "$RECIPES/$id", family.parentToken, RECIPE_BODY.replace("Carbonara", "Carbonara 2"))
            val deleted = client.call(HttpMethod.Delete, "$RECIPES/$id", family.parentToken)
            val gone = client.call(HttpMethod.Get, "$RECIPES/$id", family.parentToken)

            assertEquals(listOf("Kind"), updated.recipe().notes.map { it.text })
            assertEquals(HttpStatusCode.NoContent, deleted.status)
            assertEquals(HttpStatusCode.NotFound, gone.status)
        }

    @Test
    fun `REQ-MEAL-067 unauthenticated note requests are rejected`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)

            val response = client.call(HttpMethod.Put, "$RECIPES/$id/notes/mine", null, noteBody("x"))

            assertEquals(HttpStatusCode.Unauthorized, response.status)
        }
}
