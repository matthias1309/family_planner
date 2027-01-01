package de.familyplanner.meals.web

import de.familyplanner.api.model.RecipeImageResponse
import de.familyplanner.core.auth.AUTH_DEVICE
import de.familyplanner.core.auth.principalOrThrow
import de.familyplanner.core.auth.requireParent
import de.familyplanner.core.auth.toActor
import de.familyplanner.core.error.AppException
import de.familyplanner.meals.recipe.IMAGE_TOO_LARGE
import de.familyplanner.meals.recipe.NOT_A_JPEG
import de.familyplanner.meals.recipe.RECIPE_IMAGE_BYTES_MAX
import de.familyplanner.meals.recipe.RecipeImageService
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import de.familyplanner.api.model.RecipeImage as ApiRecipeImage

/** Name of the limit for image reads; the app module registers it. */
const val RECIPE_IMAGE_RATE_LIMIT = "recipe-images"

private const val IMAGE_PATH = "/api/v1/meals/recipes/{recipeId}/image"

/** An image never changes under its ID, so the app may keep it (it requests `?v=<imageId>`). */
private const val IMMUTABLE_CACHE = "private, max-age=31536000, immutable"

/** Recipe images as raw JPEG bytes (ADR-0020). Reads have their own rate limit. */
fun Route.recipeImageRoutes(images: RecipeImageService) {
    rateLimit(RateLimitName(RECIPE_IMAGE_RATE_LIMIT)) {
        authenticate(AUTH_DEVICE) {
            get(IMAGE_PATH) {
                call.principalOrThrow()
                val image = images.get(call.recipeId())
                call.response.header(HttpHeaders.CacheControl, IMMUTABLE_CACHE)
                call.response.header(HttpHeaders.ETag, "\"${image.imageId.value}\"")
                call.response.header("X-Content-Type-Options", "nosniff")
                call.respondBytes(image.content, ContentType.Image.JPEG)
            }
        }
    }
    authenticate(AUTH_DEVICE) {
        put(IMAGE_PATH) {
            // Reject children before reading their body.
            val actor = call.requireParent().toActor()
            val recipeId = call.recipeId()
            val imageId = images.save(actor, recipeId, call.receiveJpeg())
            call.respond(RecipeImageResponse(success = true, data = ApiRecipeImage(imageId = imageId.value)))
        }
        delete(IMAGE_PATH) {
            val actor = call.requireParent().toActor()
            images.delete(actor, call.recipeId())
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

/** Compares the header text: parsing a malformed Content-Type would throw and end in a 500. */
private fun ApplicationCall.declaresJpeg(): Boolean =
    request.headers[HttpHeaders.ContentType]
        ?.substringBefore(';')
        ?.trim()
        .equals(ContentType.Image.JPEG.toString(), ignoreCase = true)

/**
 * Takes only a body that arrived in full: an aborted upload would otherwise replace a good image with a fragment.
 * Therefore `Content-Length` is required, and an oversized body is rejected before it is read.
 */
private suspend fun ApplicationCall.receiveJpeg(): ByteArray {
    val declared = request.contentLength()
    headerRejection(declared)?.let { throw AppException.Validation(it) }
    val bytes = receiveChannel().readBuffer(RECIPE_IMAGE_BYTES_MAX.toLong()).readByteArray()
    if (bytes.size.toLong() != declared) throw AppException.Validation("Upload unvollständig")
    return bytes
}

/** Why the upload is refused without reading it, or null. */
private fun ApplicationCall.headerRejection(declared: Long?): String? =
    when {
        !declaresJpeg() -> NOT_A_JPEG
        declared == null -> "Content-Length fehlt"
        declared > RECIPE_IMAGE_BYTES_MAX -> IMAGE_TOO_LARGE
        else -> null
    }
