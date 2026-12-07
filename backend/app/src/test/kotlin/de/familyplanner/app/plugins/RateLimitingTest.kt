package de.familyplanner.app.plugins

import io.ktor.http.HttpMethod
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val RECIPE_ID = "7f3a739d-3527-4a2c-a2fe-bae15ff8cab1"
private const val PATH = "/api/v1/meals/recipes/$RECIPE_ID/image"

class RateLimitingTest {
    @Test
    fun `REQ-MEAL-080 image reads with and without cache key are exempt from the global limit`() {
        assertTrue(isRecipeImageRead(HttpMethod.Get, PATH, ""))
        assertTrue(isRecipeImageRead(HttpMethod.Get, PATH, "v=$RECIPE_ID"))
    }

    /** Routing fails to decode these, so the image limit would never see them. */
    @Test
    fun `REQ-MEAL-080 urls that may not reach the image limit stay in the global limit`() {
        assertFalse(isRecipeImageRead(HttpMethod.Get, "/api/v1/meals/recipes/%zz/image", ""))
        assertFalse(isRecipeImageRead(HttpMethod.Get, PATH, "v=%zz"))
        assertFalse(isRecipeImageRead(HttpMethod.Get, PATH, "v=$RECIPE_ID&x=%zz"))
        assertFalse(isRecipeImageRead(HttpMethod.Get, "$PATH/", ""))
    }

    @Test
    fun `REQ-MEAL-080 writes and other paths stay in the global limit`() {
        assertFalse(isRecipeImageRead(HttpMethod.Put, PATH, ""))
        assertFalse(isRecipeImageRead(HttpMethod.Delete, PATH, ""))
        assertFalse(isRecipeImageRead(HttpMethod.Get, "/api/v1/meals/recipes/$RECIPE_ID", ""))
    }
}
