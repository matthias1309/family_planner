package de.familyplanner.app

import de.familyplanner.api.model.ActivityListResponse
import de.familyplanner.api.model.ActivityResponse
import de.familyplanner.api.model.DiaryEntry
import de.familyplanner.api.model.DiaryEntryListResponse
import de.familyplanner.api.model.DiaryEntryResponse
import de.familyplanner.api.model.IdeaResponse
import de.familyplanner.api.model.Mood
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DIARY = "/api/v1/leisure/diary"
private const val DUE = "/api/v1/leisure/activities/due"
private const val UNKNOWN = "00000000-0000-0000-0000-000000000000"
private const val PAST = "2026-10-10"

/** The fixed clock stands on Wednesday 2026-10-14. */
class LeisureDiaryApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    private suspend fun HttpResponse.entry(): DiaryEntry = checkNotNull(json.decodeFromString<DiaryEntryResponse>(bodyAsText()).data)

    private suspend fun HttpClient.plannedId(
        family: Family,
        ideaId: String,
        date: String = PAST,
    ): String {
        val response = plan(family.parentToken, ideaId, input(family.childId, date))
        return checkNotNull(json.decodeFromString<ActivityResponse>(response.bodyAsText()).data).id
    }

    private suspend fun HttpClient.complete(
        token: String,
        activityId: String,
        who: String,
        invalidRequestExpected: Boolean = false,
    ) = call(
        HttpMethod.Post,
        "/api/v1/leisure/activities/$activityId/completion",
        token,
        """{"participantIds":[$who]}""",
        invalidRequestExpected = invalidRequestExpected,
    )

    private suspend fun HttpClient.rate(
        token: String,
        entryId: String,
        body: String,
        invalidRequestExpected: Boolean = false,
    ) = call(HttpMethod.Put, "$DIARY/$entryId/ratings/mine", token, body, invalidRequestExpected = invalidRequestExpected)

    private suspend fun HttpClient.diary(token: String): List<DiaryEntry> =
        checkNotNull(
            json.decodeFromString<DiaryEntryListResponse>(call(HttpMethod.Get, DIARY, token).bodyAsText()).data,
        )

    private suspend fun HttpClient.dueIds(token: String): List<String> {
        val response = call(HttpMethod.Get, DUE, token)
        return checkNotNull(json.decodeFromString<ActivityListResponse>(response.bodyAsText()).data).map { it.id }
    }

    @Test
    fun `REQ-LEIS-020 parent completes a past activity, the entry is in the diary and the idea has no votes`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val ideaId = client.idea(family.parentToken)
            val idea = "/api/v1/leisure/ideas/$ideaId"
            client.call(HttpMethod.Put, "$idea/votes/mine", family.childToken)
            val activityId = client.plannedId(family, ideaId)

            val response = client.complete(family.parentToken, activityId, "\"${family.childId}\"")

            assertEquals(HttpStatusCode.Created, response.status)
            val entry = response.entry()
            assertEquals(listOf(family.childId), entry.participantIds)
            assertEquals(Triple("Zoo", PAST, activityId), Triple(entry.title, entry.startDate, entry.activityId))
            assertEquals(listOf(entry), client.diary(family.childToken))
            assertEquals(entry, client.call(HttpMethod.Get, "$DIARY/${entry.id}", family.childToken).entry())
            val reloaded = client.call(HttpMethod.Get, idea, family.parentToken).bodyAsText()
            assertTrue(checkNotNull(json.decodeFromString<IdeaResponse>(reloaded).data).voterIds.isEmpty())
        }

    @Test
    fun `REQ-LEIS-020 completion checks role, input, existence and state`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val ideaId = client.idea(family.parentToken)
            val past = client.plannedId(family, ideaId)
            val future = client.plannedId(family, ideaId, "2026-10-17")
            val who = "\"${family.childId}\""

            val child = client.complete(family.childToken, past, "", invalidRequestExpected = true)
            assertEquals(HttpStatusCode.Forbidden, child.status)
            val empty = client.complete(family.parentToken, past, "", invalidRequestExpected = true)
            assertEquals(HttpStatusCode.BadRequest, empty.status)
            assertEquals(HttpStatusCode.NotFound, client.complete(family.parentToken, UNKNOWN, who).status)
            assertEquals(HttpStatusCode.Conflict, client.complete(family.parentToken, future, who).status)
            assertEquals(HttpStatusCode.Created, client.complete(family.parentToken, past, who).status)
            assertEquals(HttpStatusCode.Conflict, client.complete(family.parentToken, past, who).status)
        }

    @Test
    fun `REQ-LEIS-020 a past activity is due until completed, then locked and marked`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.plannedId(family, client.idea(family.parentToken))
            assertEquals(listOf(id), client.dueIds(family.parentToken))
            assertEquals(HttpStatusCode.Forbidden, client.call(HttpMethod.Get, DUE, family.childToken).status)

            val entryId = client.complete(family.parentToken, id, "\"${family.childId}\"").entry().id

            assertTrue(client.dueIds(family.parentToken).isEmpty())
            val cancel = "/api/v1/leisure/activities/$id/cancellation"
            assertEquals(HttpStatusCode.Conflict, client.call(HttpMethod.Post, cancel, family.parentToken).status)

            val entry = "$DIARY/$entryId"
            assertEquals(HttpStatusCode.Forbidden, client.call(HttpMethod.Delete, entry, family.childToken).status)
            assertEquals(HttpStatusCode.NoContent, client.call(HttpMethod.Delete, entry, family.parentToken).status)
            assertEquals(HttpStatusCode.NotFound, client.call(HttpMethod.Get, entry, family.parentToken).status)
            assertEquals(listOf(id), client.dueIds(family.parentToken))
        }

    @Test
    fun `REQ-LEIS-021 a child rates, the parent sees it and rating again replaces it`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val activityId = client.plannedId(family, client.idea(family.parentToken))
            val entryId = client.complete(family.parentToken, activityId, "\"${family.childId}\"").entry().id

            client.rate(family.childToken, entryId, """{"mood":"LOVED","comment":"Die Giraffen!"}""")
            val seen =
                client
                    .diary(family.parentToken)
                    .single()
                    .ratings
                    .single()
            assertEquals(Triple(family.childId, Mood.LOVED, "Die Giraffen!"), Triple(seen.memberId, seen.mood, seen.comment))

            val replaced =
                client
                    .rate(family.childToken, entryId, """{"mood":"OKAY"}""")
                    .entry()
                    .ratings
                    .single()
            assertEquals(Mood.OKAY, replaced.mood)
            assertNull(replaced.comment)
            val invalid = client.rate(family.childToken, entryId, """{"mood":"MEH"}""", invalidRequestExpected = true)
            assertEquals(HttpStatusCode.BadRequest, invalid.status)
            val unknown = client.rate(family.childToken, UNKNOWN, """{"mood":"LIKED"}""")
            assertEquals(HttpStatusCode.NotFound, unknown.status)
        }

    @Test
    fun `REQ-LEIS-023 the diary lists newest first and keeps entries when the idea is deleted`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val ideaId = client.idea(family.parentToken)
            val who = "\"${family.childId}\""
            listOf("2026-10-01", PAST).forEach {
                client.complete(family.parentToken, client.plannedId(family, ideaId, it), who)
            }

            val deleted = client.call(HttpMethod.Delete, "/api/v1/leisure/ideas/$ideaId", family.parentToken)

            assertEquals(HttpStatusCode.NoContent, deleted.status)
            val entries = client.diary(family.childToken)
            assertEquals(listOf(PAST, "2026-10-01"), entries.map { it.startDate })
            assertTrue(entries.all { it.ideaId == null && it.activityId == null })
        }
}
