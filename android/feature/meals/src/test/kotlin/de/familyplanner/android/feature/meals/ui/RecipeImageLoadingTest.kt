package de.familyplanner.android.feature.meals.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import de.familyplanner.android.core.data.network.createHttpClient
import de.familyplanner.android.core.data.session.DefaultSessionEvents
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.ui.image.createRecipeImageLoader
import de.familyplanner.android.feature.meals.ui.image.recipeImageRequest
import de.familyplanner.android.feature.meals.ui.image.recipeImageUrl
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertIs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RecipeImageLoadingTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var server: MockWebServer
    private lateinit var loader: ImageLoader

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        loader = createRecipeImageLoader(context, createHttpClient(InMemorySessionStore(parentSession), DefaultSessionEvents()))
    }

    @After
    fun tearDown() {
        loader.diskCache?.clear()
        loader.shutdown()
        server.close()
    }

    private fun enqueueImage() {
        val bytes = ByteArrayOutputStream()
        Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 80, bytes)
        server.enqueue(
            MockResponse
                .Builder()
                .addHeader("Content-Type", "image/jpeg")
                .body(Buffer().write(bytes.toByteArray()))
                .build(),
        )
    }

    private fun load(
        url: String,
        imageId: String,
    ) = runBlocking { loader.execute(recipeImageRequest(context, url, imageId)) }

    private fun url(imageId: String) = recipeImageUrl(server.url("/").toString(), "r-1", imageId)

    @Test
    fun `REQ-MEAL-070 image url names recipe and version`() {
        assertEquals(
            "https://planner.home.arpa:8095/api/v1/meals/recipes/r-1/image?v=img-1",
            recipeImageUrl("https://planner.home.arpa:8095/", "r-1", "img-1"),
        )
    }

    @Test
    fun `REQ-MEAL-070 image is fetched from the pi with the device token`() {
        enqueueImage()

        assertIs<SuccessResult>(load(url("img-1"), "img-1"))

        assertEquals("Bearer ${parentSession.token}", server.takeRequest().headers["Authorization"])
    }

    @Test
    fun `REQ-MEAL-080 loaded image is shown without the server`() {
        enqueueImage()
        val first = url("img-1")
        load(first, "img-1")
        loader.memoryCache?.clear()
        server.close()

        assertIs<SuccessResult>(load(first, "img-1"))
    }

    @Test
    fun `REQ-MEAL-080 a replaced image is not served from the old cache`() {
        enqueueImage()
        load(url("img-1"), "img-1")
        enqueueImage()

        assertIs<SuccessResult>(load(url("img-2"), "img-2"))

        assertEquals(2, server.requestCount)
    }

    @Test
    fun `REQ-MEAL-074 an image that cannot be loaded is an error and keeps the placeholder`() {
        server.enqueue(MockResponse.Builder().code(404).build())

        assertIs<ErrorResult>(load(url("img-1"), "img-1"))
    }
}
