package de.familyplanner.leisure.web

import de.familyplanner.api.model.ActivityListResponse
import de.familyplanner.api.model.ActivityResponse
import de.familyplanner.core.auth.AUTH_DEVICE
import de.familyplanner.core.auth.principalOrThrow
import de.familyplanner.core.auth.requireParent
import de.familyplanner.core.auth.toActor
import de.familyplanner.core.auth.uuidParameter
import de.familyplanner.leisure.activity.Activity
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.activity.ActivityService
import de.familyplanner.leisure.idea.IdeaId
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import de.familyplanner.api.model.ActivityInput as ApiActivityInput

/** Writing routes check the role before reading the body (403 before 400). */
fun Route.activityRoutes(activities: ActivityService) {
    authenticate(AUTH_DEVICE) {
        get("/api/v1/leisure/activities") {
            call.respond(ActivityListResponse(success = true, data = activities.list().map { it.toApi() }))
        }
        get("/api/v1/leisure/activities/due") {
            call.requireParent()
            val due = activities.due(call.principalOrThrow().toActor())
            call.respond(ActivityListResponse(success = true, data = due.map { it.toApi() }))
        }
        post("/api/v1/leisure/ideas/{ideaId}/activities") {
            call.requireParent()
            val actor = call.principalOrThrow().toActor()
            val ideaId = IdeaId(call.uuidParameter("ideaId"))
            val activity = activities.plan(actor, ideaId, call.receive<ApiActivityInput>().toInput())
            call.respondActivity(activity, HttpStatusCode.Created)
        }
        put("/api/v1/leisure/activities/{activityId}") {
            call.requireParent()
            val actor = call.principalOrThrow().toActor()
            val id = call.activityId()
            call.respondActivity(activities.reschedule(actor, id, call.receive<ApiActivityInput>().toInput()))
        }
        post("/api/v1/leisure/activities/{activityId}/cancellation") {
            call.requireParent()
            call.respondActivity(activities.cancel(call.principalOrThrow().toActor(), call.activityId()))
        }
    }
}

private fun ApplicationCall.activityId() = ActivityId(uuidParameter("activityId"))

private suspend fun ApplicationCall.respondActivity(
    activity: Activity,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(status, ActivityResponse(success = true, data = activity.toApi()))
