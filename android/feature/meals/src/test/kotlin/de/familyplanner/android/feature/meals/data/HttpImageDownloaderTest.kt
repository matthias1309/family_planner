package de.familyplanner.android.feature.meals.data

import de.familyplanner.android.core.data.network.createExternalHttpClient
import de.familyplanner.android.feature.meals.data.recipe.HttpImageDownloader
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageLimits
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

class HttpImageDownloaderTest {
    private val bytes = byteArrayOf(-1, -40, -1, 1, 2, 3)
    private lateinit var server: MockWebServer
    private val downloader = HttpImageDownloader(createExternalHttpClient())

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun enqueue(
        code: Int = 200,
        type: String = "image/jpeg",
        body: ByteArray = bytes,
        chunked: Boolean = false,
    ) {
        val response = MockResponse.Builder().code(code).addHeader("Content-Type", type)
        val buffer = Buffer().write(body)
        server.enqueue(if (chunked) response.chunkedBody(buffer, 64 * 1024).build() else response.body(buffer).build())
    }

    private fun download() = runBlocking { downloader.download(server.url("/a.jpg").toString()) }

    @Test
    fun `REQ-MEAL-075 image response is returned`() {
        enqueue()

        assertContentEquals(bytes, download())
    }

    @Test
    fun `REQ-MEAL-075 download sends no authorization header`() {
        enqueue()

        download()

        assertNull(server.takeRequest().headers["Authorization"])
    }

    @Test
    fun `REQ-MEAL-075 error status gives nothing`() {
        enqueue(code = 404)

        assertNull(download())
    }

    @Test
    fun `REQ-MEAL-075 non image response gives nothing`() {
        enqueue(type = "text/html", body = "<html>captcha</html>".toByteArray())

        assertNull(download())
    }

    @Test
    fun `REQ-MEAL-077 oversized image gives nothing`() {
        val tooLarge = ByteArray(RecipeImageLimits.DOWNLOAD_BYTES_MAX.toInt() + 1)
        enqueue(body = tooLarge)
        assertNull(download())

        // Ohne Content-Length greift die Grenze beim Lesen.
        enqueue(body = tooLarge, chunked = true)
        assertNull(download())
    }

    @Test
    fun `REQ-MEAL-075 unreachable host and unusable url give nothing`() =
        runBlocking {
            val url = server.url("/a.jpg").toString()
            server.close()

            assertNull(downloader.download(url))
            assertNull(downloader.download("kein link"))
        }
}
