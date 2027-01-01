package de.familyplanner.leisure.web

import de.familyplanner.api.model.ApproveIdeaRequest
import de.familyplanner.api.model.IdeaListResponse
import de.familyplanner.api.model.IdeaResponse
import de.familyplanner.api.model.RejectIdeaRequest
import de.familyplanner.core.auth.AUTH_DEVICE
import de.familyplanner.core.auth.principalOrThrow
import de.familyplanner.core.auth.requireParent
import de.familyplanner.core.auth.toActor
import de.familyplanner.core.auth.uuidParameter
import de.familyplanner.core.error.AppException
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaId
import de.familyplanner.leisure.idea.IdeaReviewService
import de.familyplanner.leisure.idea.IdeaService
import de.familyplanner.leisure.idea.IdeaVoteService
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
import java.time.Instant
import de.familyplanner.api.model.IdeaInput as ApiIdeaInput

/**
 * Parent-only routes check the role before reading the body (403 before 400). Rights on a single idea are checked in the
 * services, so that unknown/invisible (404) comes before forbidden (403).
 */
fun Route.ideaRoutes(
    ideas: IdeaService,
    reviews: IdeaReviewService,
    votes: IdeaVoteService,
) {
    authenticate(AUTH_DEVICE) {
        ideaCrudRoutes(ideas)
        reviewRoutes(reviews)
        voteRoutes(votes)
    }
}

private fun Route.ideaCrudRoutes(ideas: IdeaService) {
    get("/api/v1/leisure/ideas") {
        val visible = ideas.list(call.actor())
        call.respond(IdeaListResponse(success = true, data = visible.map { it.toApi() }))
    }
    post("/api/v1/leisure/ideas") {
        val actor = call.actor()
        val idea = ideas.create(actor, call.receive<ApiIdeaInput>().toInput())
        call.respondIdea(idea, HttpStatusCode.Created)
    }
    get("/api/v1/leisure/ideas/{ideaId}") {
        call.respondIdea(ideas.get(call.actor(), call.ideaId()))
    }
    put("/api/v1/leisure/ideas/{ideaId}") {
        val actor = call.actor()
        val id = call.ideaId()
        call.respondIdea(ideas.update(actor, id, call.receive<ApiIdeaInput>().toInput()))
    }
    delete("/api/v1/leisure/ideas/{ideaId}") {
        ideas.delete(call.actor(), call.ideaId())
        call.respond(HttpStatusCode.NoContent)
    }
}

private fun Route.reviewRoutes(reviews: IdeaReviewService) {
    post("/api/v1/leisure/ideas/{ideaId}/approval") {
        call.requireParent()
        val actor = call.actor()
        val id = call.ideaId()
        val seen = seenVersion(call.receive<ApproveIdeaRequest>().updatedAt)
        call.respondIdea(reviews.approve(actor, id, seen))
    }
    post("/api/v1/leisure/ideas/{ideaId}/rejection") {
        call.requireParent()
        val actor = call.actor()
        val id = call.ideaId()
        val request = call.receive<RejectIdeaRequest>()
        call.respondIdea(reviews.reject(actor, id, seenVersion(request.updatedAt), request.reason))
    }
}

private fun Route.voteRoutes(votes: IdeaVoteService) {
    put("/api/v1/leisure/ideas/{ideaId}/votes/mine") {
        call.respondIdea(votes.vote(call.actor(), call.ideaId()))
    }
    delete("/api/v1/leisure/ideas/{ideaId}/votes/mine") {
        call.respondIdea(votes.unvote(call.actor(), call.ideaId()))
    }
}

private fun seenVersion(updatedAt: String): Instant =
    runCatching { Instant.parse(updatedAt) }.getOrNull() ?: throw AppException.Validation("Ungültiger Wert für 'updatedAt'")

private fun ApplicationCall.actor() = principalOrThrow().toActor()

private fun ApplicationCall.ideaId() = IdeaId(uuidParameter("ideaId"))

private suspend fun ApplicationCall.respondIdea(
    idea: Idea,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(status, IdeaResponse(success = true, data = idea.toApi()))
