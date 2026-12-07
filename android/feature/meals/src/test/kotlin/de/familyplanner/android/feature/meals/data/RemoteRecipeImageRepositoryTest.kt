package de.familyplanner.android.feature.meals.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.feature.meals.data.recipe.RecipeImageApi
import de.familyplanner.android.feature.meals.data.recipe.RemoteRecipeImageRepository
import de.familyplanner.api.client.MealsApi
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class RemoteRecipeImageRepositoryTest {
    private val json = createJson()
    private val jpeg = byteArrayOf(-1, -40, -1, 1, 2, 3)
    private lateinit var server: MockWebServer
    private lateinit var repository: RemoteRecipeImageRepository

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val retrofit = createRetrofit(ServerConfig(server.url("/").toString()), OkHttpClient(), json)
        repository =
            RemoteRecipeImageRepository(retrofit.create(RecipeImageApi::class.java), retrofit.create(MealsApi::class.java), json)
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

    @Test
    fun `REQ-MEAL-076 upload puts raw jpeg with content length`() =
        runTest {
            enqueue(200, """{"success":true,"data":{"imageId":"img-1"}}""")

            val result = repository.upload("r-1", jpeg)

            assertEquals(ApiResult.Success("img-1"), result)
            val request = server.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals("/api/v1/meals/recipes/r-1/image", request.url.encodedPath)
            assertEquals("image/jpeg", request.headers["Content-Type"])
            // Der Server lehnt chunked ab (Phase 10a).
            assertEquals(jpeg.size.toString(), request.headers["Content-Length"])
            assertContentEquals(jpeg, request.body?.toByteArray())
        }

    @Test
    fun `REQ-MEAL-076 upload by a child is reported as forbidden`() =
        runTest {
            enqueue(403, """{"success":false,"error":{"code":"FORBIDDEN","message":"nur Eltern"}}""")

            assertEquals(ApiResult.Failure(AppError.Forbidden), repository.upload("r-1", jpeg))
        }

    @Test
    fun `REQ-MEAL-076 delete succeeds without content`() =
        runTest {
            enqueue(204)

            assertEquals(ApiResult.Success(Unit), repository.delete("r-1"))
            assertEquals("DELETE", server.takeRequest().method)
        }
}
