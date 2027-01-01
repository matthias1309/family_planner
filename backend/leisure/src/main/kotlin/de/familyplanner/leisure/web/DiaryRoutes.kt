package de.familyplanner.leisure.web

import de.familyplanner.api.model.CompleteActivityRequest
import de.familyplanner.api.model.DiaryEntryListResponse
import de.familyplanner.api.model.DiaryEntryResponse
import de.familyplanner.api.model.RateDiaryEntryRequest
import de.familyplanner.core.auth.AUTH_DEVICE
import de.familyplanner.core.auth.principalOrThrow
import de.familyplanner.core.auth.requireParent
import de.familyplanner.core.auth.toActor
import de.familyplanner.core.auth.uuidParameter
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.diary.DiaryEntry
import de.familyplanner.leisure.diary.DiaryEntryId
import de.familyplanner.leisure.diary.DiaryService
import de.familyplanner.leisure.diary.Mood
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put

/** Parent-only routes check the role before reading the body (403 before 400). */
fun Route.diaryRoutes(diary: DiaryService) {
    authenticate(AUTH_DEVICE) {
        post("/api/v1/leisure/activities/{activityId}/completion") {
            call.requireParent()
            val actor = call.principalOrThrow().toActor()
            val activityId = ActivityId(call.uuidParameter("activityId"))
            val request = call.receive<CompleteActivityRequest>()
            call.respondEntry(diary.complete(actor, activityId, request.participantIds), HttpStatusCode.Created)
        }
        get("/api/v1/leisure/diary") {
            call.respond(DiaryEntryListResponse(success = true, data = diary.list().map { it.toApi() }))
        }
        get("/api/v1/leisure/diary/{entryId}") {
            call.respondEntry(diary.get(call.entryId()))
        }
        put("/api/v1/leisure/diary/{entryId}/ratings/mine") {
            val actor = call.principalOrThrow().toActor()
            val id = call.entryId()
            val request = call.receive<RateDiaryEntryRequest>()
            call.respondEntry(diary.rate(actor, id, Mood.valueOf(request.mood.name), request.comment))
        }
        delete("/api/v1/leisure/diary/{entryId}") {
            call.requireParent()
            diary.delete(call.principalOrThrow().toActor(), call.entryId())
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private fun ApplicationCall.entryId() = DiaryEntryId(uuidParameter("entryId"))

private suspend fun ApplicationCall.respondEntry(
    entry: DiaryEntry,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(status, DiaryEntryResponse(success = true, data = entry.toApi()))
