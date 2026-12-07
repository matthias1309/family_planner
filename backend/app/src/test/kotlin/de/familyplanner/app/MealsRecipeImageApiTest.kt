package de.familyplanner.app

import de.familyplanner.api.model.DishResponse
import de.familyplanner.api.model.RecipeImageResponse
import de.familyplanner.api.model.RecipeListResponse
import de.familyplanner.api.model.RecipeResponse
import de.familyplanner.api.model.WeekPlanResponse
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.ByteReadChannel
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val RECIPES = "/api/v1/meals/recipes"
private const val RECIPE_BODY =
    """{"name":"Carbonara","servings":4,"ingredients":[{"name":"Spaghetti","quantity":500.0,"unit":"g"}],"steps":["Kochen"]}"""
private const val ONE_MEGABYTE = 1_048_576
private const val GLOBAL_LIMIT = 20

private fun jpeg(
    size: Int = 1000,
    marker: Byte = 0,
): ByteArray {
    val signature = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    return ByteArray(size) { signature.getOrElse(it) { marker } }
}

/** The client refuses to set an unparsable Content-Type itself, so the header travels with the content. */
private fun rawContentType(
    value: String,
    bytes: ByteArray,
) = object : OutgoingContent.ByteArrayContent() {
    override val headers = headersOf(HttpHeaders.ContentType, value)

    override fun bytes(): ByteArray = bytes
}

/** A JPEG body whose [declared] length (null: chunked) need not match what is sent. */
private fun streamed(
    bytes: ByteArray,
    declared: Long?,
) = object : OutgoingContent.ReadChannelContent() {
    override val contentType = ContentType.Image.JPEG
    override val contentLength = declared

    override fun readFrom(): ByteReadChannel = ByteReadChannel(bytes)
}

private fun image(recipeId: String) = "$RECIPES/$recipeId/image"

class MealsRecipeImageApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start(config: AppConfig = testConfig(dir)) = application { module(config, FIXED_NOW) }

    private suspend fun HttpClient.createRecipeId(token: String): String {
        val response = call(HttpMethod.Post, RECIPES, token, RECIPE_BODY)
        assertEquals(HttpStatusCode.Created, response.status)
        return checkNotNull(json.decodeFromString<RecipeResponse>(response.bodyAsText()).data).id
    }

    /** `call` only speaks JSON, so uploads go out here; the JSON answer is still checked against the contract. */
    private suspend fun HttpClient.upload(
        token: String?,
        recipeId: String,
        bytes: ByteArray,
        type: ContentType = ContentType.Image.JPEG,
    ): HttpResponse {
        val response =
            request(image(recipeId)) {
                method = HttpMethod.Put
                token?.let { bearerAuth(it) }
                contentType(type)
                setBody(bytes)
            }
        contract.assertValid("PUT", image(recipeId), response, invalidRequestExpected = true)
        return response
    }

    private suspend fun HttpClient.uploadedImageId(
        token: String,
        recipeId: String,
        bytes: ByteArray = jpeg(),
    ): String {
        val response = upload(token, recipeId, bytes)
        assertEquals(HttpStatusCode.OK, response.status)
        return checkNotNull(json.decodeFromString<RecipeImageResponse>(response.bodyAsText()).data).imageId
    }

    /** Binary answers are not run through the text based contract validator. */
    private suspend fun HttpClient.download(
        token: String?,
        recipeId: String,
    ): HttpResponse = request(image(recipeId)) { token?.let { bearerAuth(it) } }

    private suspend fun HttpClient.imageIdInRecipe(
        token: String,
        recipeId: String,
    ): String? {
        val response = call(HttpMethod.Get, "$RECIPES/$recipeId", token)
        return checkNotNull(json.decodeFromString<RecipeResponse>(response.bodyAsText()).data).imageId
    }

    private suspend fun HttpClient.imageIdInList(token: String): String? {
        val response = call(HttpMethod.Get, RECIPES, token)
        return checkNotNull(json.decodeFromString<RecipeListResponse>(response.bodyAsText()).data).single().imageId
    }

    @Test
    fun `REQ-MEAL-076 parent uploads image and everyone can read it`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)

            val imageId = client.uploadedImageId(family.parentToken, id, jpeg(marker = 3))
            val response = client.download(family.childToken, id)

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(ContentType.Image.JPEG, response.contentType())
            assertContentEquals(jpeg(marker = 3), response.bodyAsBytes())
            assertEquals("private, max-age=31536000, immutable", response.headers[HttpHeaders.CacheControl])
            assertEquals("\"$imageId\"", response.headers[HttpHeaders.ETag])
            assertEquals("nosniff", response.headers["X-Content-Type-Options"])
        }

    @Test
    fun `REQ-MEAL-076 replacing changes imageId in recipe and list`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            assertNull(client.imageIdInList(family.parentToken))

            val first = client.uploadedImageId(family.parentToken, id)
            val second = client.uploadedImageId(family.parentToken, id, jpeg(marker = 2))

            assertNotEquals(first, second)
            assertEquals(second, client.imageIdInRecipe(family.childToken, id))
            assertEquals(second, client.imageIdInList(family.childToken))
        }

    @Test
    fun `REQ-MEAL-076 child cannot upload or delete`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            val imageId = client.uploadedImageId(family.parentToken, id)

            val upload = client.upload(family.childToken, id, jpeg(marker = 9))
            val delete = client.call(HttpMethod.Delete, image(id), family.childToken)

            assertEquals(HttpStatusCode.Forbidden, upload.status)
            assertEquals(HttpStatusCode.Forbidden, delete.status)
            assertEquals(imageId, client.imageIdInRecipe(family.parentToken, id))
        }

    @Test
    fun `REQ-MEAL-077 oversized, empty, png and wrong content type are rejected`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            val imageId = client.uploadedImageId(family.parentToken, id)
            val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A)

            val rejected =
                listOf(
                    client.upload(family.parentToken, id, jpeg(ONE_MEGABYTE + 1)),
                    client.upload(family.parentToken, id, ByteArray(0)),
                    client.upload(family.parentToken, id, png),
                    client.upload(family.parentToken, id, jpeg(), ContentType.Image.PNG),
                )

            assertEquals(List(rejected.size) { HttpStatusCode.BadRequest }, rejected.map { it.status })
            assertEquals(imageId, client.imageIdInRecipe(family.parentToken, id))
        }

    @Test
    fun `REQ-MEAL-077 malformed content type is rejected as invalid input`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)

            val response =
                client.request(image(id)) {
                    method = HttpMethod.Put
                    bearerAuth(family.parentToken)
                    setBody(rawContentType("jpeg", jpeg()))
                }

            assertEquals(HttpStatusCode.BadRequest, response.status)
        }

    @Test
    fun `REQ-MEAL-077 interrupted or unsized upload keeps the old image`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            val imageId = client.uploadedImageId(family.parentToken, id)

            val statuses =
                listOf(streamed(jpeg(18), declared = 5000L), streamed(jpeg(18), declared = null)).map { body ->
                    client
                        .request(image(id)) {
                            method = HttpMethod.Put
                            bearerAuth(family.parentToken)
                            setBody(body)
                        }.status
                }

            assertEquals(List(2) { HttpStatusCode.BadRequest }, statuses)
            assertEquals(imageId, client.imageIdInRecipe(family.parentToken, id))
        }

    @Test
    fun `REQ-MEAL-077 image of exactly one megabyte is accepted`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)

            client.uploadedImageId(family.parentToken, id, jpeg(ONE_MEGABYTE))

            assertEquals(ONE_MEGABYTE, client.download(family.parentToken, id).bodyAsBytes().size)
        }

    @Test
    fun `REQ-MEAL-076 delete removes image and is idempotent`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            client.uploadedImageId(family.parentToken, id)

            val first = client.call(HttpMethod.Delete, image(id), family.parentToken)
            val second = client.call(HttpMethod.Delete, image(id), family.parentToken)

            assertEquals(HttpStatusCode.NoContent, first.status)
            assertEquals(HttpStatusCode.NoContent, second.status)
            assertEquals(HttpStatusCode.NotFound, client.download(family.parentToken, id).status)
            assertNull(client.imageIdInRecipe(family.parentToken, id))
        }

    @Test
    fun `REQ-MEAL-073 dish from recipe carries recipeImageId`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            val body =
                """{"date":"2026-10-19","cookId":"${family.childId}","name":"Carbonara",""" +
                    """"ingredients":["Nudeln"],"recipeId":"$id","servings":4}"""
            client.makeChildCook(family)
            val created = client.call(HttpMethod.Post, "/api/v1/meals/dishes", family.parentToken, body)
            assertEquals(HttpStatusCode.Created, created.status)
            assertNull(checkNotNull(json.decodeFromString<DishResponse>(created.bodyAsText()).data).recipeImageId)

            val imageId = client.uploadedImageId(family.parentToken, id)
            val week = client.call(HttpMethod.Get, "/api/v1/meals/weeks/2026-10-19/plan", family.childToken)

            val days = checkNotNull(json.decodeFromString<WeekPlanResponse>(week.bodyAsText()).data).days
            assertEquals(imageId, days.mapNotNull { it.dish }.single().recipeImageId)
        }

    @Test
    fun `REQ-MEAL-073 answers to recipe and dish writes keep the image id`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            val imageId = client.uploadedImageId(family.parentToken, id)
            val dishBody =
                """{"date":"2026-10-19","cookId":"${family.childId}","name":"Carbonara",""" +
                    """"ingredients":["Nudeln"],"recipeId":"$id","servings":4}"""
            client.makeChildCook(family)

            val recipe = client.call(HttpMethod.Put, "$RECIPES/$id", family.parentToken, RECIPE_BODY)
            val created = client.call(HttpMethod.Post, "/api/v1/meals/dishes", family.parentToken, dishBody)
            val dish = checkNotNull(json.decodeFromString<DishResponse>(created.bodyAsText()).data)
            val updated = client.call(HttpMethod.Put, "/api/v1/meals/dishes/${dish.id}", family.parentToken, dishBody)

            assertEquals(imageId, checkNotNull(json.decodeFromString<RecipeResponse>(recipe.bodyAsText()).data).imageId)
            assertEquals(imageId, dish.recipeImageId)
            assertEquals(imageId, checkNotNull(json.decodeFromString<DishResponse>(updated.bodyAsText()).data).recipeImageId)
        }

    @Test
    fun `REQ-MEAL-073 deleting the recipe removes its image`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            client.uploadedImageId(family.parentToken, id)

            client.call(HttpMethod.Delete, "$RECIPES/$id", family.parentToken)

            assertEquals(HttpStatusCode.NotFound, client.download(family.parentToken, id).status)
        }

    @Test
    fun `REQ-MEAL-076 unknown recipe returns 404 and bad id 400`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val missing = UUID.randomUUID().toString()

            assertEquals(HttpStatusCode.NotFound, client.download(family.parentToken, missing).status)
            assertEquals(HttpStatusCode.NotFound, client.upload(family.parentToken, missing, jpeg()).status)
            assertEquals(HttpStatusCode.NotFound, client.call(HttpMethod.Delete, image(missing), family.parentToken).status)
            assertEquals(HttpStatusCode.BadRequest, client.download(family.parentToken, "no-uuid").status)
        }

    @Test
    fun `REQ-MEAL-076 unauthenticated requests are rejected`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)

            assertEquals(HttpStatusCode.Unauthorized, client.download(null, id).status)
            assertEquals(HttpStatusCode.Unauthorized, client.upload(null, id, jpeg()).status)
            assertEquals(HttpStatusCode.Unauthorized, client.call(HttpMethod.Delete, image(id)).status)
        }

    @Test
    fun `REQ-MEAL-080 many image reads do not hit the global rate limit`() =
        testApplication {
            start(testConfig(dir, RateLimits(globalPerMinute = GLOBAL_LIMIT, pairingPerMinute = 100, recipeImagesPerTenSeconds = 100)))
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            client.uploadedImageId(family.parentToken, id)

            val reads = List(GLOBAL_LIMIT * 2) { client.download(family.childToken, id).status }

            assertEquals(setOf(HttpStatusCode.OK), reads.toSet())
            assertEquals(HttpStatusCode.OK, client.call(HttpMethod.Get, RECIPES, family.childToken).status)
        }

    @Test
    fun `REQ-MEAL-080 image reads have their own limit and still work when the global one is used up`() =
        testApplication {
            start(testConfig(dir, RateLimits(globalPerMinute = GLOBAL_LIMIT, pairingPerMinute = 100, recipeImagesPerTenSeconds = 3)))
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            client.uploadedImageId(family.parentToken, id)
            val global = List(GLOBAL_LIMIT) { client.call(HttpMethod.Get, RECIPES, family.childToken).status }
            assertTrue(HttpStatusCode.TooManyRequests in global)

            val reads = List(4) { client.download(family.childToken, id).status }

            assertEquals(List(3) { HttpStatusCode.OK } + HttpStatusCode.TooManyRequests, reads)
        }

    @Test
    fun `REQ-MEAL-080 image reads with the cache key are exempt from the global limit too`() =
        testApplication {
            start(testConfig(dir, RateLimits(globalPerMinute = GLOBAL_LIMIT, pairingPerMinute = 100, recipeImagesPerTenSeconds = 100)))
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
            val imageId = client.uploadedImageId(family.parentToken, id)

            val reads = List(GLOBAL_LIMIT * 2) { client.request("${image(id)}?v=$imageId") { bearerAuth(family.childToken) }.status }

            assertEquals(setOf(HttpStatusCode.OK), reads.toSet())
        }

    @Test
    fun `REQ-MEAL-080 image reads without a token are limited as well`() =
        testApplication {
            start(testConfig(dir, RateLimits(globalPerMinute = 100, pairingPerMinute = 100, recipeImagesPerTenSeconds = 3)))
            val missing = UUID.randomUUID().toString()

            val reads = List(4) { client.download(null, missing).status }

            assertEquals(List(3) { HttpStatusCode.Unauthorized } + HttpStatusCode.TooManyRequests, reads)
        }

    /** Unsent images stay in memory, so one sender must not be able to start hundreds at once. */
    @Test
    fun `REQ-MEAL-080 one sender can start at most 100 image reads within ten seconds`() =
        testApplication {
            start(testConfig(dir, RateLimits()))
            val missing = UUID.randomUUID().toString()

            val reads = List(101) { client.download(null, missing).status }

            assertEquals(List(100) { HttpStatusCode.Unauthorized } + HttpStatusCode.TooManyRequests, reads)
        }
}
