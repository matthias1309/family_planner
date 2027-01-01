package de.familyplanner.meals.web

import de.familyplanner.api.model.RecipeNotesResponse
import de.familyplanner.api.model.SaveRecipeNoteRequest
import de.familyplanner.core.auth.AUTH_DEVICE
import de.familyplanner.core.auth.principalOrThrow
import de.familyplanner.core.auth.toActor
import de.familyplanner.core.auth.uuidParameter
import de.familyplanner.core.member.MemberId
import de.familyplanner.meals.recipe.RecipeNote
import de.familyplanner.meals.recipe.RecipeNoteService
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.put

/** The author of a written note is always the token's member (ADR-0019); no route takes an author for writes. */
fun Route.recipeNoteRoutes(notes: RecipeNoteService) {
    authenticate(AUTH_DEVICE) {
        put("/api/v1/meals/recipes/{recipeId}/notes/mine") {
            val actor = call.principalOrThrow().toActor()
            val text = call.receive<SaveRecipeNoteRequest>().text
            call.respondNotes(notes.saveOwn(actor, call.recipeId(), text))
        }
        delete("/api/v1/meals/recipes/{recipeId}/notes/mine") {
            val actor = call.principalOrThrow().toActor()
            call.respondNotes(notes.deleteOwn(actor, call.recipeId()))
        }
        delete("/api/v1/meals/recipes/{recipeId}/notes/{memberId}") {
            val actor = call.principalOrThrow().toActor()
            call.respondNotes(notes.delete(actor, call.recipeId(), MemberId(call.uuidParameter("memberId"))))
        }
    }
}

private suspend fun ApplicationCall.respondNotes(notes: List<RecipeNote>) =
    respond(RecipeNotesResponse(success = true, data = notes.toApiNotes()))
