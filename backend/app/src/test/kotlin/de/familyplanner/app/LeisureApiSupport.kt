package de.familyplanner.app

import de.familyplanner.api.model.IdeaResponse
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod

/** Creates an idea and returns its id; a parent's idea is approved right away. */
suspend fun HttpClient.idea(token: String): String {
    val response = call(HttpMethod.Post, "/api/v1/leisure/ideas", token, """{"title":"Zoo","emoji":"🦒"}""")
    return checkNotNull(json.decodeFromString<IdeaResponse>(response.bodyAsText()).data).id
}

fun input(
    who: String,
    date: String = "2026-10-17",
    extra: String = ""","startTime":"14:00"""",
) = """{"startDate":"$date","participantIds":["$who"]$extra}"""

suspend fun HttpClient.plan(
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
