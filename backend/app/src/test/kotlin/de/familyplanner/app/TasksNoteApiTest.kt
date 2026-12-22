package de.familyplanner.app

import de.familyplanner.api.model.CatalogTaskResponse
import de.familyplanner.api.model.TaskBoardResponse
import de.familyplanner.api.model.TaskCard
import de.familyplanner.api.model.TaskCardListResponse
import de.familyplanner.api.model.TaskCardResponse
import io.ktor.client.HttpClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val TASKS = "/api/v1/tasks"

class TasksNoteApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    private suspend fun HttpClient.catalogTask(
        family: Family,
        title: String = "Staub wischen",
        childSelectable: Boolean = false,
    ): String {
        val body = """{"title":"$title","points":2,"childSelectable":$childSelectable}"""
        val response = call(HttpMethod.Post, "$TASKS/catalog", family.parentToken, body)
        return checkNotNull(json.decodeFromString<CatalogTaskResponse>(response.bodyAsText()).data).id
    }

    private suspend fun HttpClient.assign(
        family: Family,
        catalogIds: List<String>,
        notes: String,
        invalidRequestExpected: Boolean = false,
    ): HttpResponse {
        val ids = catalogIds.joinToString { "\"$it\"" }
        val body = """{"memberId":"${family.childId}","catalogTaskIds":[$ids],"notes":$notes}"""
        return call(HttpMethod.Post, "$TASKS/cards", family.parentToken, body, invalidRequestExpected = invalidRequestExpected)
    }

    private fun noteEntry(
        catalogId: String,
        note: String,
    ) = """{"catalogTaskId":"$catalogId","note":"$note"}"""

    private suspend fun HttpResponse.cards(): List<TaskCard> = checkNotNull(json.decodeFromString<TaskCardListResponse>(bodyAsText()).data)

    private suspend fun HttpResponse.card(): TaskCard = checkNotNull(json.decodeFromString<TaskCardResponse>(bodyAsText()).data)

    private suspend fun HttpClient.boardCards(token: String): List<TaskCard> =
        checkNotNull(json.decodeFromString<TaskBoardResponse>(call(HttpMethod.Get, "$TASKS/board", token).bodyAsText()).data)
            .lanes
            .single()
            .cards

    private suspend fun HttpClient.setNote(
        token: String,
        cardId: String,
        body: String,
        invalidRequestExpected: Boolean = false,
    ) = call(HttpMethod.Put, "$TASKS/cards/$cardId/note", token, body, invalidRequestExpected = invalidRequestExpected)

    private suspend fun ApplicationTestBuilder.familyWithNote(): Pair<Family, TaskCard> {
        val family = setupFamilyWithChild()
        val id = client.catalogTask(family)
        return family to client.assign(family, listOf(id), "[${noteEntry(id, "Heizung")}]").cards().single()
    }

    @Test
    fun `REQ-TASK-029 parent assigns with a note and everyone sees it`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val dusting = client.catalogTask(family)
            val bath = client.catalogTask(family, "Bad putzen")

            val response = client.assign(family, listOf(dusting, bath), "[${noteEntry(dusting, "Auch die Heizung")}]")

            assertEquals(HttpStatusCode.Created, response.status)
            assertEquals(listOf("Auch die Heizung", null), response.cards().map { it.note })
            for (token in listOf(family.parentToken, family.childToken)) {
                val byTask = client.boardCards(token).associate { it.catalogTaskId to it.note }
                assertEquals(mapOf<String?, String?>(dusting to "Auch die Heizung", bath to null), byTask)
            }
        }

    @Test
    fun `REQ-TASK-029 parent changes and clears the note`() =
        testApplication {
            start()
            val (family, card) = familyWithNote()

            val changed = client.setNote(family.parentToken, card.id, """{"note":"Fenster"}""")
            assertEquals(HttpStatusCode.OK, changed.status)
            assertEquals("Fenster", changed.card().note)

            val cleared = client.setNote(family.parentToken, card.id, """{"note":null}""")
            assertEquals(HttpStatusCode.OK, cleared.status)
            assertNull(cleared.card().note)
        }

    @Test
    fun `REQ-TASK-029 missing key does not clear the note`() =
        testApplication {
            start()
            val (family, card) = familyWithNote()

            val response = client.setNote(family.parentToken, card.id, "{}", invalidRequestExpected = true)

            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertEquals("Heizung", client.boardCards(family.parentToken).single().note)
        }

    @Test
    fun `REQ-TASK-029 too long or non-text note is rejected`() =
        testApplication {
            start()
            val (family, card) = familyWithNote()
            val tooLong = "x".repeat(201)

            for (body in listOf("""{"note":"$tooLong"}""", """{"note":5}""")) {
                val response = client.setNote(family.parentToken, card.id, body, invalidRequestExpected = true)
                assertEquals(HttpStatusCode.BadRequest, response.status, body)
            }
            val id = checkNotNull(card.catalogTaskId)
            val assigned = client.assign(family, listOf(id), "[${noteEntry(id, tooLong)}]", invalidRequestExpected = true)
            assertEquals(HttpStatusCode.BadRequest, assigned.status)
            assertEquals(listOf("Heizung"), client.boardCards(family.parentToken).map { it.note })
        }

    @Test
    fun `REQ-TASK-029 note for a task outside the call is rejected`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.catalogTask(family)

            val response = client.assign(family, listOf(id), "[${noteEntry(UUID.randomUUID().toString(), "Heizung")}]")

            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertTrue(client.boardCards(family.parentToken).isEmpty())
        }

    @Test
    fun `REQ-TASK-029 child cannot change a note`() =
        testApplication {
            start()
            val (family, card) = familyWithNote()

            val response = client.setNote(family.childToken, card.id, """{"note":"Nichts tun"}""")

            assertEquals(HttpStatusCode.Forbidden, response.status)
            assertEquals("Heizung", client.boardCards(family.childToken).single().note)
        }

    @Test
    fun `REQ-TASK-029 done card keeps its note in the history`() =
        testApplication {
            start()
            val (family, card) = familyWithNote()
            client.call(HttpMethod.Post, "$TASKS/cards/${card.id}/report", family.childToken)
            client.call(HttpMethod.Post, "$TASKS/cards/${card.id}/acceptance", family.parentToken)

            val response = client.setNote(family.parentToken, card.id, """{"note":"Fenster"}""")

            assertEquals(HttpStatusCode.Conflict, response.status)
            val history = client.call(HttpMethod.Get, "$TASKS/members/${family.childId}/history", family.childToken)
            assertEquals("Heizung", history.cards().single().note)
        }

    @Test
    fun `REQ-TASK-029 self-assigned card gets 409, unknown card 404`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.catalogTask(family, childSelectable = true)
            val taken = client.call(HttpMethod.Post, "$TASKS/pool/$id/cards", family.childToken, """{"alreadyDone":false}""")
            val body = """{"note":"Heizung"}"""

            assertEquals(HttpStatusCode.Conflict, client.setNote(family.parentToken, taken.card().id, body).status)
            assertEquals(HttpStatusCode.NotFound, client.setNote(family.parentToken, UUID.randomUUID().toString(), body).status)
        }
}
