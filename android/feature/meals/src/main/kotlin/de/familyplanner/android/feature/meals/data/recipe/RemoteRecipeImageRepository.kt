package de.familyplanner.android.feature.meals.data.recipe

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.apiCall
import de.familyplanner.android.core.data.apiCallNoContent
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageRepository
import de.familyplanner.api.client.MealsApi
import de.familyplanner.api.model.RecipeImageResponse
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.PUT
import retrofit2.http.Path

private val JPEG = "image/jpeg".toMediaType()

/**
 * Von Hand statt `MealsApi.saveRecipeImage`: Der Generator erzeugt dort `@Body java.io.File`, wofür Retrofit keinen
 * Konverter hat. Pfad wie in `api/openapi.yaml`.
 */
interface RecipeImageApi {
    @PUT("api/v1/meals/recipes/{recipeId}/image")
    suspend fun save(
        @Path("recipeId") recipeId: String,
        @Body body: RequestBody,
    ): Response<RecipeImageResponse>
}

class RemoteRecipeImageRepository(
    private val images: RecipeImageApi,
    private val meals: MealsApi,
    private val json: Json,
) : RecipeImageRepository {
    override suspend fun upload(
        recipeId: String,
        jpeg: ByteArray,
    ): ApiResult<String> =
        // Ein Byte-Array hat eine bekannte Länge: Der Server verlangt Content-Length (kein chunked).
        apiCall(json, { images.save(recipeId, jpeg.toRequestBody(JPEG)) }) { it.data?.imageId }

    override suspend fun delete(recipeId: String): ApiResult<Unit> = apiCallNoContent(json) { meals.deleteRecipeImage(recipeId) }
}
