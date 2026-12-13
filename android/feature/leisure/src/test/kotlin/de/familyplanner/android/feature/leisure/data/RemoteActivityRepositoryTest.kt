package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.activity.ActivityStatus
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.nextWeek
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
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class RemoteActivityRepositoryTest {
    private val json = createJson()
    private lateinit var server: MockWebServer
    private lateinit var repository: RemoteActivityRepository

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val retrofit = createRetrofit(ServerConfig(server.url("/").toString()), OkHttpClient(), json)
        repository = RemoteActivityRepository(retrofit.create(LeisureApi::class.java), json)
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

    private fun activityJson(
        startDate: String = "2026-12-19",
        status: String = "PLANNED",
    ) = """{"id":"x","ideaId":"i-1","ideaTitle":"Kletterhalle","ideaEmoji":"🧗","startDate":"$startDate",""" +
        """"participantIds":["p-1","c-1"],"status":"$status",""" +
        """"createdAt":"2026-12-12T10:00:00Z","updatedAt":"2026-12-12T10:00:00Z"}"""

    @Test
    fun `REQ-LEIS-010 lists planned and cancelled activities`() =
        runTest {
            enqueue(200, ok("[${activityJson()},${activityJson(status = "CANCELLED")}]"))

            val result = repository.list() as ApiResult.Success

            assertEquals(activity("x"), result.data.first())
            assertEquals(ActivityStatus.CANCELLED, result.data.last().status)
        }

    @Test
    fun `an unreadable date is a server error`() =
        runTest {
            enqueue(200, ok("[${activityJson(startDate = "bald")}]"))

            assertEquals(ApiResult.Failure(AppError.Server), repository.list())
        }

    @Test
    fun `REQ-LEIS-010 planning sends date, time and participants`() =
        runTest {
            enqueue(201, ok(activityJson()))
            val draft = ScheduleDraft(nextWeek, hasStartTime = true, startTime = LocalTime.of(14, 0), participantIds = listOf("p-1"))

            repository.plan("i-1", draft)

            val request = server.takeRequest()
            assertTrue(request.target.endsWith("/api/v1/leisure/ideas/i-1/activities"))
            assertEquals("""{"startDate":"2026-12-19","participantIds":["p-1"],"startTime":"14:00"}""", request.body?.utf8())
        }

    @Test
    fun `REQ-LEIS-011 moving and cancelling use the activity`() =
        runTest {
            enqueue(200, ok(activityJson()))
            enqueue(409, """{"success":false,"error":{"code":"CONFLICT","message":"Schon abgesagt"}}""")

            repository.reschedule("x", ScheduleDraft(nextWeek, participantIds = listOf("p-1")))
            val cancelled = repository.cancel("x")

            assertTrue(server.takeRequest().target.endsWith("/api/v1/leisure/activities/x"))
            assertTrue(server.takeRequest().target.endsWith("/api/v1/leisure/activities/x/cancellation"))
            assertEquals(ApiResult.Failure(AppError.Conflict("Schon abgesagt")), cancelled)
        }

    @Test
    fun `REQ-LEIS-020 loads due activities and knows completed ones`() =
        runTest {
            val completed = activityJson().replace(""""status":"PLANNED",""", """"status":"PLANNED","diaryEntryId":"d",""")
            enqueue(200, ok("[$completed]"))

            val result = repository.due() as ApiResult.Success

            assertEquals(listOf(activity("x", diaryEntryId = "d")), result.data)
            assertTrue(server.takeRequest().target.endsWith("/api/v1/leisure/activities/due"))
        }
}
