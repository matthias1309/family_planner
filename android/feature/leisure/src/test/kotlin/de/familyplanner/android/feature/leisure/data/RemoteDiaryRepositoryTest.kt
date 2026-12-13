package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRating
import de.familyplanner.android.feature.leisure.domain.diary.Mood
import de.familyplanner.android.feature.leisure.fakes.diaryEntry
import de.familyplanner.api.client.LeisureApi
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class RemoteDiaryRepositoryTest {
    private val json = createJson()
    private lateinit var server: MockWebServer
    private lateinit var repository: RemoteDiaryRepository

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val retrofit = createRetrofit(ServerConfig(server.url("/").toString()), OkHttpClient(), json)
        repository = RemoteDiaryRepository(retrofit.create(LeisureApi::class.java), json)
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun enqueue(
        code: Int,
        body: String,
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .addHeader("Content-Type", "application/json")
            .build(),
    )

    private fun ok(data: String) = """{"success":true,"data":$data}"""

    private fun entryJson(mood: String = "LOVED") =
        """{"id":"d","activityId":"x","ideaId":"i-1","title":"Kletterhalle","emoji":"🧗","startDate":"2026-12-12",""" +
            """"participantIds":["p-1","c-1"],"completedAt":"2026-12-12T12:00:00Z",""" +
            """"ratings":[{"memberId":"c-1","mood":"$mood","comment":"Toll","ratedAt":"2026-12-12T12:00:00Z"}]}"""

    private val rated = diaryEntry("d", ratings = listOf(DiaryRating("c-1", Mood.LOVED, "Toll")))

    private fun request() = server.takeRequest().let { Triple(it.method, it.target, it.body?.utf8().orEmpty()) }

    @Test
    fun `REQ-LEIS-023 lists and reads entries`() =
        runTest {
            enqueue(200, ok("[${entryJson()}]"))
            enqueue(200, ok(entryJson()))

            assertEquals(ApiResult.Success(listOf(rated)), repository.list())
            assertEquals(ApiResult.Success(rated), repository.get("d"))

            assertTrue(request().second.endsWith("/api/v1/leisure/diary"))
            assertTrue(request().second.endsWith("/api/v1/leisure/diary/d"))
        }

    @Test
    fun `an unknown mood is a server error`() =
        runTest {
            enqueue(200, ok("[${entryJson(mood = "MEH")}]"))

            assertEquals(ApiResult.Failure(AppError.Server), repository.list())
        }

    @Test
    fun `REQ-LEIS-020 completing sends the participants`() =
        runTest {
            enqueue(201, ok(entryJson()))

            assertEquals(ApiResult.Success(rated), repository.complete("x", listOf("p-1", "c-1")))

            val (method, target, body) = request()
            assertEquals("POST", method)
            assertTrue(target.endsWith("/api/v1/leisure/activities/x/completion"))
            assertEquals("""{"participantIds":["p-1","c-1"]}""", body)
        }

    @Test
    fun `REQ-LEIS-021 rating sends mood and comment`() =
        runTest {
            enqueue(200, ok(entryJson()))

            repository.rate("d", Mood.LOVED, "Toll")

            val (method, target, body) = request()
            assertEquals("PUT", method)
            assertTrue(target.endsWith("/api/v1/leisure/diary/d/ratings/mine"))
            assertEquals("""{"mood":"LOVED","comment":"Toll"}""", body)
        }

    @Test
    fun `REQ-LEIS-020 deleting and conflicts`() =
        runTest {
            enqueue(204, "")
            enqueue(409, """{"success":false,"error":{"code":"CONFLICT","message":"Schon erledigt"}}""")

            assertEquals(ApiResult.Success(Unit), repository.delete("d"))
            assertEquals(ApiResult.Failure(AppError.Conflict("Schon erledigt")), repository.complete("x", listOf("p-1")))

            assertEquals("DELETE", request().first)
        }
}
