package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.Actor
import de.familyplanner.core.member.MemberId
import org.slf4j.LoggerFactory
import java.time.Clock

private const val RECIPE_NOT_FOUND = "Rezept nicht gefunden"
private const val FOREIGN_NOTE_FORBIDDEN = "Nur eigene Notizen oder Eltern"

/** Notes on recipes (ADR-0019): the author is always the acting member; only parents delete foreign notes. */
class RecipeNoteService(
    private val notes: RecipeNoteRepository,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(RecipeNoteService::class.java)

    suspend fun list(recipeId: RecipeId): List<RecipeNote> =
        (notes.findByRecipe(recipeId) ?: throw AppException.NotFound(RECIPE_NOT_FOUND)).newestFirst()

    suspend fun saveOwn(
        actor: Actor,
        recipeId: RecipeId,
        text: String,
    ): List<RecipeNote> {
        val note = RecipeNote(recipeId, actor.id, validatedNoteText(text), clock.instant())
        if (notes.upsert(note) == RecipeNoteOutcome.RECIPE_NOT_FOUND) throw AppException.NotFound(RECIPE_NOT_FOUND)
        log.info("Recipe note saved: recipe={} member={}", recipeId.value, actor.id.value)
        return list(recipeId)
    }

    suspend fun deleteOwn(
        actor: Actor,
        recipeId: RecipeId,
    ): List<RecipeNote> = delete(actor, recipeId, actor.id)

    suspend fun delete(
        actor: Actor,
        recipeId: RecipeId,
        author: MemberId,
    ): List<RecipeNote> {
        if (author != actor.id && !actor.isParent) throw AppException.Forbidden(FOREIGN_NOTE_FORBIDDEN)
        if (notes.delete(recipeId, author) == RecipeNoteOutcome.RECIPE_NOT_FOUND) throw AppException.NotFound(RECIPE_NOT_FOUND)
        log.info("Recipe note deleted: recipe={} member={} by={}", recipeId.value, author.value, actor.id.value)
        return list(recipeId)
    }
}
