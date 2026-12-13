package de.familyplanner.android.feature.calendar.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.calendar.domain.EntryDraft
import de.familyplanner.android.feature.calendar.fakes.leisureOrigin
import de.familyplanner.android.feature.calendar.fakes.today
import de.familyplanner.android.feature.calendar.fakes.window
import de.familyplanner.api.client.CalendarApi
import de.familyplanner.api.client.MembersApi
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
class RemoteCalendarRepositoryTest {
    private val json = createJson()
    private lateinit var server: MockWebServer
    private lateinit var repository: RemoteCalendarRepository
    private lateinit var members: RemoteMemberDirectory

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val retrofit = createRetrofit(ServerConfig(server.url("/").toString()), OkHttpClient(), json)
        repository = RemoteCalendarRepository(retrofit.create(CalendarApi::class.java), json)
        members = RemoteMemberDirectory(retrofit.create(MembersApi::class.java), json)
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

    private fun ok(data: String) = """{"success":true,"data":$data}"""

    private fun entryJson(
        startDate: String = "2026-12-19",
        extra: String = "",
    ) = """{"id":"e-1","title":"Kletterhalle","emoji":"🧗","startDate":"$startDate","participantIds":["p-1"],""" +
        """"createdAt":"2026-12-12T10:00:00Z","updatedAt":"2026-12-12T10:00:00Z"$extra}"""

    @Test
    fun `REQ-CAL-001 lists the window and maps entries with their origin`() =
        runTest {
            val origin = """{"source":"leisure.activity","sourceId":"a-1","targetType":"leisure.idea","targetId":"i-1"}"""
            enqueue(200, ok("[${entryJson(extra = ""","startTime":"14:00","origin":$origin""")}]"))

            val result = repository.list(window)

            val entry = (result as ApiResult.Success).data.single()
            assertEquals(Schedule(today.plusDays(7), LocalTime.of(14, 0), null, null), entry.schedule)
            assertEquals(leisureOrigin, entry.origin)
            assertTrue(server.takeRequest().target.endsWith("/api/v1/calendar/entries?from=2026-12-01&to=2027-11-30"))
        }

    @Test
    fun `an unreadable date is a server error`() =
        runTest {
            enqueue(200, ok("[${entryJson(startDate = "morgen")}]"))

            assertEquals(ApiResult.Failure(AppError.Server), repository.list(window))
        }

    @Test
    fun `REQ-CAL-002 a new all-day entry is sent without empty fields`() =
        runTest {
            enqueue(201, ok(entryJson()))
            val schedule = ScheduleDraft(today, participantIds = listOf("p-1"))

            repository.create(EntryDraft(title = "Oma", schedule = schedule))

            val body = server.takeRequest().body?.utf8()
            assertEquals("""{"title":"Oma","startDate":"2026-12-12","participantIds":["p-1"]}""", body)
        }

    @Test
    fun `REQ-CAL-002 changing a source entry is a conflict`() =
        runTest {
            enqueue(409, """{"success":false,"error":{"code":"CONFLICT","message":"An der Quelle ändern"}}""")
            val draft = EntryDraft(title = "x", schedule = ScheduleDraft(today, participantIds = listOf("p-1")))

            assertEquals(ApiResult.Failure(AppError.Conflict("An der Quelle ändern")), repository.update("e-1", draft))
        }

    @Test
    fun `REQ-CAL-002 deleting uses no content`() =
        runTest {
            enqueue(204)

            assertEquals(ApiResult.Success(Unit), repository.delete("e-1"))
        }

    @Test
    fun `members keep the server order`() =
        runTest {
            enqueue(200, ok("[${memberJson("c-1", "Ben", "CHILD")},${memberJson("p-1", "Anna", "PARENT")}]"))

            assertEquals(ApiResult.Success(listOf("c-1" to "Ben", "p-1" to "Anna")), members.members())
        }

    private fun memberJson(
        id: String,
        name: String,
        role: String,
    ) = """{"id":"$id","name":"$name","role":"$role","createdAt":"2026-01-01T00:00:00Z"}"""
}
