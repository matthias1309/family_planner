package de.familyplanner.app

import de.familyplanner.api.model.Activity
import de.familyplanner.api.model.ActivityListResponse
import de.familyplanner.api.model.ActivityResponse
import de.familyplanner.api.model.ActivityStatus
import de.familyplanner.api.model.IdeaResponse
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

private const val ACTIVITIES = "/api/v1/leisure/activities"

/** The fixed clock stands on Wednesday 2026-10-14. */
class LeisureActivitiesApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    private suspend fun HttpResponse.activity(): Activity = checkNotNull(json.decodeFromString<ActivityResponse>(bodyAsText()).data)

    private suspend fun HttpClient.idea(token: String): String {
        val response = call(HttpMethod.Post, "/api/v1/leisure/ideas", token, """{"title":"Zoo","emoji":"🦒"}""")
        return checkNotNull(json.decodeFromString<IdeaResponse>(response.bodyAsText()).data).id
    }

    private fun input(
        who: String,
        date: String = "2026-10-17",
        extra: String = ""","startTime":"14:00"""",
    ) = """{"startDate":"$date","participantIds":["$who"]$extra}"""

    private suspend fun HttpClient.plan(
        token: String,
        ideaId: String,
        body: String,
        invalidRequestExpected: Boolean = false,
    ) = call(
        HttpMethod.Post,
        "/api/v1/leisure/ideas/$ideaId/activities",
        token,
        body,
        invalidRequestExpected = invalidRequestExpected,
    )

    @Test
    fun `REQ-LEIS-010 parent plans an idea and everyone sees the activity`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val ideaId = client.idea(family.parentToken)

            val response = client.plan(family.parentToken, ideaId, input(family.childId))

            assertEquals(HttpStatusCode.Created, response.status)
            val planned = response.activity()
            assertEquals(ActivityStatus.PLANNED, planned.status)
            assertEquals("Zoo" to "14:00", planned.ideaTitle to planned.startTime)
            val listed = client.call(HttpMethod.Get, ACTIVITIES, family.childToken)
            assertEquals(listOf(planned), json.decodeFromString<ActivityListResponse>(listed.bodyAsText()).data)
        }

    @Test
    fun `REQ-LEIS-010 children get 403 and invalid input 400`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val ideaId = client.idea(family.parentToken)

            val child = client.plan(family.childToken, ideaId, "{}", invalidRequestExpected = true)
            assertEquals(HttpStatusCode.Forbidden, child.status)

            val backwards = input(family.childId, extra = ""","endDate":"2026-10-16"""")
            assertEquals(HttpStatusCode.BadRequest, client.plan(family.parentToken, ideaId, backwards).status)
            val badTime = input(family.childId, extra = ""","startTime":"9:00"""")
            val rejected = client.plan(family.parentToken, ideaId, badTime, invalidRequestExpected = true)
            assertEquals(HttpStatusCode.BadRequest, rejected.status)
        }

    @Test
    fun `REQ-LEIS-010 a pending idea is 409 and an unknown one 404`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val pending = client.idea(family.childToken)

            assertEquals(HttpStatusCode.Conflict, client.plan(family.parentToken, pending, input(family.childId)).status)
            val unknown = "00000000-0000-0000-0000-000000000000"
            assertEquals(HttpStatusCode.NotFound, client.plan(family.parentToken, unknown, input(family.childId)).status)
        }

    @Test
    fun `REQ-LEIS-011 parent moves and cancels an activity`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.plan(family.parentToken, client.idea(family.parentToken), input(family.childId)).activity().id

            val moved = client.call(HttpMethod.Put, "$ACTIVITIES/$id", family.parentToken, input(family.childId, "2026-10-18", ""))
            assertEquals("2026-10-18", moved.activity().startDate)

            val cancel = "$ACTIVITIES/$id/cancellation"
            assertEquals(HttpStatusCode.Forbidden, client.call(HttpMethod.Post, cancel, family.childToken).status)
            assertEquals(ActivityStatus.CANCELLED, client.call(HttpMethod.Post, cancel, family.parentToken).activity().status)
            assertEquals(HttpStatusCode.Conflict, client.call(HttpMethod.Post, cancel, family.parentToken).status)
            val listed = client.call(HttpMethod.Get, ACTIVITIES, family.childToken)
            val statuses = json.decodeFromString<ActivityListResponse>(listed.bodyAsText()).data?.map { it.status }
            assertEquals(listOf(ActivityStatus.CANCELLED), statuses)
        }

    @Test
    fun `REQ-LEIS-003 an idea with an upcoming activity is deletable only after cancelling`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val ideaId = client.idea(family.parentToken)
            val id = client.plan(family.parentToken, ideaId, input(family.childId)).activity().id
            val idea = "/api/v1/leisure/ideas/$ideaId"

            assertEquals(HttpStatusCode.Conflict, client.call(HttpMethod.Delete, idea, family.parentToken).status)
            client.call(HttpMethod.Post, "$ACTIVITIES/$id/cancellation", family.parentToken)
            assertEquals(HttpStatusCode.NoContent, client.call(HttpMethod.Delete, idea, family.parentToken).status)
        }
}
