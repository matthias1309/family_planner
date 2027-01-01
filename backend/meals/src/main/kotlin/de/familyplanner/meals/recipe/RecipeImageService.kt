package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.Actor
import org.slf4j.LoggerFactory
import java.time.Clock
import java.util.UUID

private const val RECIPE_NOT_FOUND = "Rezept nicht gefunden"
private const val IMAGE_NOT_FOUND = "Kein Bild vorhanden"

/** Recipe images (ADR-0020): everyone reads, only parents write. */
class RecipeImageService(
    private val images: RecipeImageRepository,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val log = LoggerFactory.getLogger(RecipeImageService::class.java)

    suspend fun get(recipeId: RecipeId): RecipeImage = images.find(recipeId) ?: throw AppException.NotFound(IMAGE_NOT_FOUND)

    /** Checks in this order: role, content, recipe. A rejected upload leaves the previous image in place. */
    suspend fun save(
        actor: Actor,
        recipeId: RecipeId,
        content: ByteArray,
    ): RecipeImageId {
        requireParent(actor)
        val image = RecipeImage(recipeId, RecipeImageId(newId()), validatedJpeg(content), clock.instant())
        requireRecipe(images.save(image))
        log.info("Recipe image saved: recipe={} image={} bytes={} by={}", recipeId.value, image.imageId.value, content.size, actor.id.value)
        return image.imageId
    }

    suspend fun delete(
        actor: Actor,
        recipeId: RecipeId,
    ) {
        requireParent(actor)
        requireRecipe(images.delete(recipeId))
        log.info("Recipe image deleted: recipe={} by={}", recipeId.value, actor.id.value)
    }

    private fun requireParent(actor: Actor) {
        if (!actor.isParent) throw AppException.Forbidden()
    }

    private fun requireRecipe(outcome: RecipeImageOutcome) {
        if (outcome == RecipeImageOutcome.RECIPE_NOT_FOUND) throw AppException.NotFound(RECIPE_NOT_FOUND)
    }
}
