package de.familyplanner.android.feature.meals.domain.recipe

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Warum ein Rezept beim Nachholen kein Bild bekam (REQ-MEAL-079). */
enum class BackfillFailure { NO_SOURCE, UNREACHABLE, NO_IMAGE, IMAGE_UNREADABLE, UPLOAD_FAILED }

data class BackfillMiss(
    val recipeId: String,
    val name: String,
    val reason: BackfillFailure,
)

sealed interface BackfillProgress {
    /** [done] von [total] Rezepten sind abgearbeitet, davon [added] mit neuem Bild; [currentName] ist gerade dran. */
    data class Running(
        val done: Int,
        val total: Int,
        val currentName: String,
        val added: Int,
    ) : BackfillProgress

    data class Finished(
        val added: Int,
        val misses: List<BackfillMiss>,
    ) : BackfillProgress

    /** Lauf vorzeitig beendet (z. B. Heimnetz weg); bereits hochgeladene Bilder bleiben ([added]). */
    data class Failed(
        val error: AppError,
        val added: Int,
    ) : BackfillProgress
}

/**
 * Holt Bilder für Rezepte ohne Bild nach: Seite der Quell-URL lesen, Seitenbild laden, verkleinern, hochladen
 * (REQ-MEAL-078/079, ADR-0020). Nacheinander; Abbrechen = Coroutine des Sammlers abbrechen.
 */
class BackfillRecipeImagesUseCase(
    private val list: LoadRecipesUseCase,
    private val load: LoadRecipeUseCase,
    private val source: RecipeSource,
    private val prepare: PrepareRecipeImageUseCase,
    private val setImage: SetRecipeImageUseCase,
) {
    operator fun invoke(): Flow<BackfillProgress> =
        flow {
            val summaries =
                when (val result = list()) {
                    is ApiResult.Success -> result.data
                    is ApiResult.Failure -> return@flow emit(BackfillProgress.Failed(result.error, added = 0))
                }
            val candidates = summaries.filter { it.imageId == null }.sortedBy { it.name.lowercase() }
            var added = 0
            val misses = mutableListOf<BackfillMiss>()
            for ((index, candidate) in candidates.withIndex()) {
                emit(BackfillProgress.Running(index, candidates.size, candidate.name, added))
                when (val outcome = fetchImage(candidate)) {
                    is Outcome.Uploaded -> added++
                    is Outcome.Missed -> misses += BackfillMiss(candidate.id, candidate.name, outcome.reason)
                    is Outcome.Aborted -> return@flow emit(BackfillProgress.Failed(outcome.error, added))
                }
            }
            emit(BackfillProgress.Finished(added, misses))
        }

    private suspend fun fetchImage(candidate: RecipeSummary): Outcome {
        val recipe =
            when (val result = load(candidate.id)) {
                is ApiResult.Success -> result.data
                is ApiResult.Failure -> return result.error.abortsRun() ?: Outcome.Missed(BackfillFailure.UNREACHABLE)
            }
        val url = recipe.sourceUrl?.trim().orEmpty()
        if (url.isEmpty()) return Outcome.Missed(BackfillFailure.NO_SOURCE)
        return when (val page = source.read(url)) {
            is SourceResult.Found -> page.recipe.imageUrl?.let { upload(candidate.id, it) } ?: Outcome.Missed(BackfillFailure.NO_IMAGE)
            SourceResult.NotFound -> Outcome.Missed(BackfillFailure.NO_IMAGE)
            SourceResult.Unreachable -> Outcome.Missed(BackfillFailure.UNREACHABLE)
        }
    }

    private suspend fun upload(
        recipeId: String,
        imageUrl: String,
    ): Outcome {
        val jpeg = prepare.fromUrl(imageUrl) ?: return Outcome.Missed(BackfillFailure.IMAGE_UNREADABLE)
        return when (val upload = setImage(recipeId, jpeg)) {
            is ApiResult.Success -> Outcome.Uploaded
            is ApiResult.Failure -> upload.error.abortsRun() ?: Outcome.Missed(BackfillFailure.UPLOAD_FAILED)
        }
    }

    /** Ohne Verbindung zum Pi hat es keinen Sinn weiterzumachen. */
    private fun AppError.abortsRun(): Outcome.Aborted? =
        if (this == AppError.Network || this == AppError.Certificate) Outcome.Aborted(this) else null

    private sealed interface Outcome {
        data object Uploaded : Outcome

        data class Missed(
            val reason: BackfillFailure,
        ) : Outcome

        data class Aborted(
            val error: AppError,
        ) : Outcome
    }
}
