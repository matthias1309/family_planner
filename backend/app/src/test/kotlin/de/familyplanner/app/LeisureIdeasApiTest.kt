package de.familyplanner.app

import de.familyplanner.api.model.Idea
import de.familyplanner.api.model.IdeaListResponse
import de.familyplanner.api.model.IdeaResponse
import de.familyplanner.api.model.IdeaStatus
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

private const val IDEAS = "/api/v1/leisure/ideas"
private const val CLIMBING = """{"title":"Kletterhalle","emoji":"🧗","duration":"HALF_DAY"}"""
private const val ICE = """{"title":"Eis essen","emoji":"🍦"}"""

class LeisureIdeasApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    private suspend fun HttpResponse.idea(): Idea = checkNotNull(json.decodeFromString<IdeaResponse>(bodyAsText()).data)

    private suspend fun HttpClient.ideas(token: String): List<Idea> =
        checkNotNull(json.decodeFromString<IdeaListResponse>(call(HttpMethod.Get, IDEAS, token).bodyAsText()).data)

    private suspend fun HttpClient.createIdea(
        token: String,
        body: String = ICE,
    ): Idea {
        val response = call(HttpMethod.Post, IDEAS, token, body)
        assertEquals(HttpStatusCode.Created, response.status)
        return response.idea()
    }

    private suspend fun HttpClient.approve(
        token: String,
        idea: Idea,
    ) = call(HttpMethod.Post, "$IDEAS/${idea.id}/approval", token, """{"updatedAt":"${idea.updatedAt}"}""")

    private suspend fun HttpClient.reject(
        token: String,
        idea: Idea,
        reason: String = "Erst im Sommer",
    ) = call(HttpMethod.Post, "$IDEAS/${idea.id}/rejection", token, """{"reason":"$reason","updatedAt":"${idea.updatedAt}"}""")

    @Test
    fun `REQ-LEIS-001 parent creates an idea and the child sees it at once`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()

            val created = client.createIdea(family.parentToken, CLIMBING)

            assertEquals(IdeaStatus.APPROVED, created.status)
            assertEquals(listOf(created), client.ideas(family.childToken))
        }

    @Test
    fun `REQ-LEIS-001 child idea is pending and hidden from a sibling`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val (_, siblingToken) = client.addPairedChild(family.parentToken, "Ben")

            val created = client.createIdea(family.childToken)

            assertEquals(IdeaStatus.PENDING, created.status)
            assertEquals(family.childId, created.authorId)
            assertTrue(client.ideas(siblingToken).isEmpty())
            val detail = client.call(HttpMethod.Get, "$IDEAS/${created.id}", siblingToken)
            assertEquals(HttpStatusCode.NotFound, detail.status)
        }

    @Test
    fun `REQ-LEIS-001 invalid title, link or enum value is 400`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val invalid =
                listOf(
                    """{"title":" ","emoji":"🍦"}""",
                    """{"title":"Eis","emoji":"🍦","link":"ftp://example.org"}""",
                    """{"title":"Eis","emoji":"🍦","cost":"FREE_BEER"}""",
                    """{"title":"Eis"}""",
                )

            invalid.forEach {
                val response = client.call(HttpMethod.Post, IDEAS, family.childToken, it, invalidRequestExpected = true)
                assertEquals(HttpStatusCode.BadRequest, response.status, it)
            }
            assertTrue(client.ideas(family.parentToken).isEmpty())
        }

    @Test
    fun `REQ-LEIS-002 parent approves and the sibling sees the idea`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val (_, siblingToken) = client.addPairedChild(family.parentToken, "Ben")
            val created = client.createIdea(family.childToken)

            val approved = client.approve(family.parentToken, created).idea()

            assertEquals(IdeaStatus.APPROVED, approved.status)
            assertEquals(listOf(created.id), client.ideas(siblingToken).map { it.id })
        }

    @Test
    fun `REQ-LEIS-002 rejection reason reaches the author, the sibling gets 404`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val (_, siblingToken) = client.addPairedChild(family.parentToken, "Ben")
            val created = client.createIdea(family.childToken)

            client.reject(family.parentToken, created)

            val seen = client.ideas(family.childToken).single()
            assertEquals(IdeaStatus.REJECTED, seen.status)
            assertEquals("Erst im Sommer", seen.rejectionReason)
            assertEquals(HttpStatusCode.NotFound, client.call(HttpMethod.Get, "$IDEAS/${created.id}", siblingToken).status)
        }

    @Test
    fun `REQ-LEIS-002 child approving is 403, second decision 409, missing reason 400`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val created = client.createIdea(family.childToken)

            assertEquals(HttpStatusCode.Forbidden, client.approve(family.childToken, created).status)
            val empty =
                client.call(
                    HttpMethod.Post,
                    "$IDEAS/${created.id}/rejection",
                    family.parentToken,
                    "{}",
                    invalidRequestExpected = true,
                )
            assertEquals(HttpStatusCode.BadRequest, empty.status)
            assertEquals(HttpStatusCode.OK, client.approve(family.parentToken, created).status)
            assertEquals(HttpStatusCode.Conflict, client.reject(family.parentToken, created).status)
        }

    @Test
    fun `REQ-LEIS-002 a child gets 403 on review routes even without a valid body`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val created = client.createIdea(family.childToken)

            listOf("approval", "rejection").forEach {
                val path = "$IDEAS/${created.id}/$it"
                val response = client.call(HttpMethod.Post, path, family.childToken, "{}", invalidRequestExpected = true)
                assertEquals(HttpStatusCode.Forbidden, response.status, it)
            }
        }

    @Test
    fun `REQ-LEIS-002 approving an outdated version is 409`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val created = client.createIdea(family.childToken)
            val outdated = created.copy(updatedAt = "2026-10-14T09:00:00Z")

            assertEquals(HttpStatusCode.Conflict, client.approve(family.parentToken, outdated).status)
            assertEquals(IdeaStatus.PENDING, client.ideas(family.parentToken).single().status)
        }

    @Test
    fun `REQ-LEIS-003 child resubmits a rejected idea, editing an approved one is 409`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val created = client.createIdea(family.childToken)
            client.reject(family.parentToken, created)

            val resubmitted = client.call(HttpMethod.Put, "$IDEAS/${created.id}", family.childToken, CLIMBING).idea()
            client.approve(family.parentToken, resubmitted)
            val locked = client.call(HttpMethod.Put, "$IDEAS/${created.id}", family.childToken, ICE)
            val byParent = client.call(HttpMethod.Put, "$IDEAS/${created.id}", family.parentToken, ICE)

            assertEquals(IdeaStatus.PENDING, resubmitted.status)
            assertNull(resubmitted.rejectionReason)
            assertEquals(HttpStatusCode.Conflict, locked.status)
            assertEquals(HttpStatusCode.OK, byParent.status)
        }

    @Test
    fun `REQ-LEIS-003 parent deletes the idea of a child, a child cannot delete a parent idea`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val childIdea = client.createIdea(family.childToken)
            val parentIdea = client.createIdea(family.parentToken, CLIMBING)

            val foreign = client.call(HttpMethod.Delete, "$IDEAS/${parentIdea.id}", family.childToken)
            val deleted = client.call(HttpMethod.Delete, "$IDEAS/${childIdea.id}", family.parentToken)

            assertEquals(HttpStatusCode.Forbidden, foreign.status)
            assertEquals(HttpStatusCode.NoContent, deleted.status)
            assertEquals(listOf(parentIdea.id), client.ideas(family.parentToken).map { it.id })
        }

    @Test
    fun `REQ-LEIS-003 invalid idea id is 400, unknown one 404`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()

            val invalid = client.call(HttpMethod.Get, "$IDEAS/nope", family.parentToken, invalidRequestExpected = true)
            val unknown = client.call(HttpMethod.Get, "$IDEAS/00000000-0000-0000-0000-000000000000", family.parentToken)

            assertEquals(HttpStatusCode.BadRequest, invalid.status)
            assertEquals(HttpStatusCode.NotFound, unknown.status)
        }

    @Test
    fun `REQ-LEIS-004 list is sorted by votes and shows who voted`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val quiet = client.createIdea(family.parentToken, CLIMBING)
            val liked = client.createIdea(family.parentToken, ICE)

            client.call(HttpMethod.Put, "$IDEAS/${liked.id}/votes/mine", family.childToken)

            val list = client.ideas(family.childToken)
            assertEquals(listOf(liked.id, quiet.id), list.map { it.id })
            assertEquals(listOf(family.childId), list.first().voterIds)
        }

    @Test
    fun `REQ-LEIS-005 vote and unvote are idempotent, voting a pending idea is 409`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val approved = client.createIdea(family.parentToken)
            val pending = client.createIdea(family.childToken, CLIMBING)
            val mine = "$IDEAS/${approved.id}/votes/mine"

            client.call(HttpMethod.Put, mine, family.childToken)
            val twice = client.call(HttpMethod.Put, mine, family.childToken).idea()
            client.call(HttpMethod.Delete, mine, family.childToken)
            val removed = client.call(HttpMethod.Delete, mine, family.childToken).idea()
            val early = client.call(HttpMethod.Put, "$IDEAS/${pending.id}/votes/mine", family.childToken)

            assertEquals(listOf(family.childId), twice.voterIds)
            assertTrue(removed.voterIds.isEmpty())
            assertEquals(HttpStatusCode.Conflict, early.status)
        }
}
