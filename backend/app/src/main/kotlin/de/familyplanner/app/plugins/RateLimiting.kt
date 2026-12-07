package de.familyplanner.app.plugins

import de.familyplanner.app.RateLimits
import de.familyplanner.core.web.PAIRING_RATE_LIMIT
import de.familyplanner.meals.web.RECIPE_IMAGE_RATE_LIMIT
import io.ktor.http.HttpMethod
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.queryString
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Deliberately narrow: an exempted request has to reach the image limit of the route. Anything the routing might fail
 * to decode (and so never route) has to stay in the global limit.
 */
private val RECIPE_IMAGE_PATH = Regex("/api/v1/meals/recipes/[0-9a-fA-F-]{36}/image")
private val RECIPE_IMAGE_QUERY = Regex("(v=[0-9a-fA-F-]{1,36})?")

fun Application.configureRateLimiting(limits: RateLimits) {
    install(RateLimit) {
        global {
            rateLimiter(limit = limits.globalPerMinute, refillPeriod = 1.minutes)
            requestKey { it.request.origin.remoteHost }
            requestWeight { call, _ ->
                val request = call.request
                if (isRecipeImageRead(request.httpMethod, request.path(), request.queryString())) 0 else 1
            }
        }
        register(RateLimitName(PAIRING_RATE_LIMIT)) {
            rateLimiter(limit = limits.pairingPerMinute, refillPeriod = 1.minutes)
            requestKey { it.request.origin.remoteHost }
        }
        register(RateLimitName(RECIPE_IMAGE_RATE_LIMIT)) {
            rateLimiter(limit = limits.recipeImagesPerTenSeconds, refillPeriod = 10.seconds)
            requestKey { it.request.origin.remoteHost }
        }
    }
}

/** Image reads count only against their own limit (ADR-0020), so a first recipe list does not end in 429. */
internal fun isRecipeImageRead(
    method: HttpMethod,
    path: String,
    query: String,
): Boolean = method == HttpMethod.Get && RECIPE_IMAGE_PATH.matches(path) && RECIPE_IMAGE_QUERY.matches(query)
