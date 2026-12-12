package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDraft
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.IdeaSetting
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.fakes.VERSION
import de.familyplanner.api.client.LeisureApi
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
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class RemoteIdeaRepositoryTest {
    private val json = createJson()
    private lateinit var server: MockWebServer
    private lateinit var repository: RemoteIdeaRepository
    private lateinit var members: RemoteMemberDirectory

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val retrofit = createRetrofit(ServerConfig(server.url("/").toString()), OkHttpClient(), json)
        repository = RemoteIdeaRepository(retrofit.create(LeisureApi::class.java), json)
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

    private fun ideaJson(
        createdAt: String = "2026-12-12T09:00:00Z",
        extra: String = "",
    ) = """{"id":"i-1","title":"Eis","emoji":"🍦","status":"APPROVED","authorId":"c-1","voterIds":["p-1"],""" +
        """"createdAt":"$createdAt","updatedAt":"$VERSION"$extra}"""

    private fun body() =
        server
            .takeRequest()
            .body
            ?.utf8()
            .orEmpty()

    @Test
    fun `REQ-LEIS-001 list maps enums, empty fields and the version text`() =
        runTest {
            val extra = ""","setting":"EITHER","cost":"FREE","duration":"HALF_DAY","note":null"""
            enqueue(200, ok("[${ideaJson(extra = extra)},${ideaJson()}]"))

            val ideas = (repository.list() as ApiResult.Success).data

            val first = ideas.first()
            assertEquals(IdeaStatus.APPROVED, first.status)
            assertEquals(IdeaSetting.EITHER, first.setting)
            assertEquals(IdeaCost.FREE, first.cost)
            assertEquals(IdeaDuration.HALF_DAY, first.duration)
            assertEquals(VERSION, first.version)
            assertNull(ideas.last().setting)
        }

    @Test
    fun `REQ-LEIS-001 create and update send the draft`() =
        runTest {
            enqueue(201, ok(ideaJson()))
            enqueue(200, ok(ideaJson()))
            val draft = IdeaDraft(title = "Eis", emoji = "🍦", cost = IdeaCost.LOW, setting = IdeaSetting.INDOOR)

            repository.create(draft)
            repository.update("i-1", draft.copy(duration = IdeaDuration.SHORT))

            val created = body()
            assertEquals(true, """"cost":"LOW"""" in created && """"setting":"INDOOR"""" in created)
            assertEquals(true, """"duration":"SHORT"""" in body())
        }

    @Test
    fun `REQ-LEIS-002 approval and rejection carry the seen updatedAt exactly`() =
        runTest {
            enqueue(200, ok(ideaJson()))
            enqueue(200, ok(ideaJson()))

            repository.approve("i-1", VERSION)
            repository.reject("i-1", VERSION, "Zu teuer")

            assertEquals("""{"updatedAt":"$VERSION"}""", body())
            val rejection = body()
            assertEquals(true, """"reason":"Zu teuer"""" in rejection && """"updatedAt":"$VERSION"""" in rejection)
        }

    @Test
    fun `REQ-LEIS-002 conflict carries the server message and forbidden is mapped`() =
        runTest {
            enqueue(409, """{"success":false,"error":{"code":"CONFLICT","message":"Die Idee wurde inzwischen geändert"}}""")
            enqueue(403, """{"success":false,"error":{"code":"FORBIDDEN","message":"nein"}}""")

            assertEquals(
                AppError.Conflict("Die Idee wurde inzwischen geändert"),
                (repository.approve("i-1", VERSION) as ApiResult.Failure).error,
            )
            assertEquals(AppError.Forbidden, (repository.get("i-1") as ApiResult.Failure).error)
        }

    @Test
    fun `REQ-LEIS-005 vote, unvote and delete use their endpoints`() =
        runTest {
            enqueue(200, ok(ideaJson()))
            enqueue(200, ok(ideaJson()))
            enqueue(204)

            repository.vote("i-1")
            repository.unvote("i-1")
            assertEquals(ApiResult.Success(Unit), repository.delete("i-1"))

            assertEquals(listOf("PUT", "DELETE", "DELETE"), List(3) { server.takeRequest().method })
        }

    @Test
    fun `REQ-LEIS-001 unreadable dates are a server error instead of half a list`() =
        runTest {
            enqueue(200, ok("[${ideaJson()},${ideaJson(createdAt = "gestern")}]"))
            enqueue(200, ok(ideaJson(extra = ""","decidedAt":"bald"""")))

            assertEquals(AppError.Server, (repository.list() as ApiResult.Failure).error)
            assertEquals(AppError.Server, (repository.get("i-1") as ApiResult.Failure).error)
        }

    @Test
    fun `REQ-LEIS-004 member names come from the member list`() =
        runTest {
            enqueue(200, ok("""[{"id":"c-1","name":"Ben","role":"CHILD","createdAt":"2026-12-12T09:00:00Z"}]"""))

            assertEquals(mapOf("c-1" to "Ben"), (members.names() as ApiResult.Success).data)
        }
}
