package de.familyplanner.app

import de.familyplanner.api.model.ActivityListResponse
import de.familyplanner.api.model.ActivityResponse
import de.familyplanner.api.model.CalendarEntry
import de.familyplanner.api.model.CalendarEntryListResponse
import de.familyplanner.api.model.CalendarEntryResponse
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ENTRIES = "/api/v1/calendar/entries"
private const val OCTOBER = "$ENTRIES?from=2026-10-01&to=2026-10-31"

/** The fixed clock stands on Wednesday 2026-10-14. */
class CalendarApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    private suspend fun HttpResponse.entry(): CalendarEntry = checkNotNull(json.decodeFromString<CalendarEntryResponse>(bodyAsText()).data)

    private suspend fun HttpClient.entries(
        token: String,
        path: String = OCTOBER,
    ): List<CalendarEntry> =
        checkNotNull(json.decodeFromString<CalendarEntryListResponse>(call(HttpMethod.Get, path, token).bodyAsText()).data)

    private fun free(
        who: String,
        title: String = "Oma kommt",
        date: String = "2026-10-16",
    ) = """{"title":"$title","startDate":"$date","participantIds":["$who"]}"""

    @Test
    fun `REQ-CAL-002 parent manages a free entry which the child can read`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()

            val response = client.call(HttpMethod.Post, ENTRIES, family.parentToken, free(family.childId))

            assertEquals(HttpStatusCode.Created, response.status)
            val created = response.entry()
            assertEquals("📅", created.emoji)
            assertNull(created.origin)
            assertEquals(listOf(created), client.entries(family.childToken))
            val one = "$ENTRIES/${created.id}"
            assertEquals(created, client.call(HttpMethod.Get, one, family.childToken).entry())
            val updated = client.call(HttpMethod.Put, one, family.parentToken, free(family.childId, "Opa kommt"))
            assertEquals("Opa kommt", updated.entry().title)
            assertEquals(HttpStatusCode.NoContent, client.call(HttpMethod.Delete, one, family.parentToken).status)
            assertEquals(HttpStatusCode.NotFound, client.call(HttpMethod.Get, one, family.parentToken).status)
        }

    @Test
    fun `REQ-CAL-002 children cannot write`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val created = client.call(HttpMethod.Post, ENTRIES, family.parentToken, free(family.childId)).entry()
            val one = "$ENTRIES/${created.id}"

            val post = client.call(HttpMethod.Post, ENTRIES, family.childToken, free(family.childId))
            assertEquals(HttpStatusCode.Forbidden, post.status)
            val put = client.call(HttpMethod.Put, one, family.childToken, free(family.childId))
            assertEquals(HttpStatusCode.Forbidden, put.status)
            assertEquals(HttpStatusCode.Forbidden, client.call(HttpMethod.Delete, one, family.childToken).status)
        }

    @Test
    fun `REQ-CAL-001 a missing or invalid range is 400`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()

            listOf(ENTRIES, "$ENTRIES?from=2026-10-01", "$ENTRIES?from=2026-10-02&to=2026-10-01").forEach {
                val response = client.call(HttpMethod.Get, it, family.parentToken, invalidRequestExpected = true)
                assertEquals(HttpStatusCode.BadRequest, response.status, it)
            }
        }

    @Test
    fun `REQ-CAL-005 the next seven days contain only those entries`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            listOf("Heute" to "2026-10-14", "Dienstag" to "2026-10-20", "Danach" to "2026-10-21", "Gestern" to "2026-10-13")
                .forEach { (title, date) ->
                    client.call(HttpMethod.Post, ENTRIES, family.parentToken, free(family.childId, title, date))
                }

            val week = client.entries(family.childToken, "$ENTRIES?from=2026-10-14&to=2026-10-20")

            assertEquals(listOf("Heute", "Dienstag"), week.map { it.title })
        }

    @Test
    fun `REQ-CAL-003 a planned activity appears in the calendar, moves and disappears`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val parent = family.parentToken
            val ideaResponse = client.call(HttpMethod.Post, "/api/v1/leisure/ideas", parent, """{"title":"Zoo","emoji":"🦒"}""")
            val ideaId = checkNotNull(json.decodeFromString<IdeaResponse>(ideaResponse.bodyAsText()).data).id
            val input = """{"startDate":"2026-10-17","startTime":"14:00","participantIds":["${family.childId}"]}"""
            val planned = client.call(HttpMethod.Post, "/api/v1/leisure/ideas/$ideaId/activities", parent, input)
            val activity =
                "/api/v1/leisure/activities/" +
                    checkNotNull(json.decodeFromString<ActivityResponse>(planned.bodyAsText()).data).id

            val entry = client.entries(family.childToken).single()
            assertEquals("leisure.idea" to ideaId, entry.origin?.targetType to entry.origin?.targetId)
            assertEquals("Zoo" to "14:00", entry.title to entry.startTime)

            client.call(HttpMethod.Put, activity, parent, input.replace("2026-10-17", "2026-10-18"))
            assertEquals("2026-10-18", client.entries(parent).single().startDate)

            client.call(HttpMethod.Put, "/api/v1/leisure/ideas/$ideaId", parent, """{"title":"Tierpark","emoji":"🦁"}""")
            assertEquals("Tierpark", client.entries(parent).single().title)

            val one = "$ENTRIES/${entry.id}"
            assertEquals(HttpStatusCode.Conflict, client.call(HttpMethod.Put, one, parent, free(family.childId)).status)
            assertEquals(HttpStatusCode.Conflict, client.call(HttpMethod.Delete, one, parent).status)

            client.call(HttpMethod.Post, "$activity/cancellation", parent)
            assertTrue(client.entries(parent).isEmpty())
        }

    @Test
    fun `REQ-LEIS-011 removing a participant reaches the activity and the calendar`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val parent = family.parentToken
            val both = client.call(HttpMethod.Get, "/api/v1/members", parent).bodyAsText()
            val parentId = Regex(""""id":"([^"]+)"""").findAll(both).map { it.groupValues[1] }.first { it != family.childId }
            val idea = client.call(HttpMethod.Post, "/api/v1/leisure/ideas", parent, """{"title":"Zoo","emoji":"🦒"}""")
            val ideaId = checkNotNull(json.decodeFromString<IdeaResponse>(idea.bodyAsText()).data).id

            fun input(vararg ids: String) = """{"startDate":"2026-10-17","participantIds":[${ids.joinToString { "\"$it\"" }}]}"""
            val planned =
                client.call(HttpMethod.Post, "/api/v1/leisure/ideas/$ideaId/activities", parent, input(parentId, family.childId))
            val id = checkNotNull(json.decodeFromString<ActivityResponse>(planned.bodyAsText()).data).id

            client.call(HttpMethod.Put, "/api/v1/leisure/activities/$id", parent, input(parentId))

            val activities = client.call(HttpMethod.Get, "/api/v1/leisure/activities", family.childToken).bodyAsText()
            val activity = checkNotNull(json.decodeFromString<ActivityListResponse>(activities).data).single()
            assertEquals(listOf(parentId), activity.participantIds)
            assertEquals(listOf(parentId), client.entries(family.childToken).single().participantIds)
        }
}
