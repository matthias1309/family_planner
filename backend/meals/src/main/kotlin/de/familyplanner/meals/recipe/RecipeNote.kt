package de.familyplanner.meals.recipe

import de.familyplanner.core.error.validatedName
import de.familyplanner.core.member.MemberId
import java.time.Instant

const val NOTE_TEXT_MAX = 500

/** One member's note on a recipe; at most one per (recipe, author). */
data class RecipeNote(
    val recipeId: RecipeId,
    val author: MemberId,
    val text: String,
    val updatedAt: Instant,
)

/** Trims and requires 1..[NOTE_TEXT_MAX] characters. */
fun validatedNoteText(value: String): String = validatedName(value, "Notiz", NOTE_TEXT_MAX)

/** Latest change first; ties by author id for a stable order. */
fun List<RecipeNote>.newestFirst(): List<RecipeNote> =
    sortedWith(
        compareByDescending<RecipeNote> {
            it.updatedAt
        }.thenBy { it.author.value },
    )

/** Result of a note write that needs the recipe to exist. */
enum class RecipeNoteOutcome { DONE, RECIPE_NOT_FOUND }
