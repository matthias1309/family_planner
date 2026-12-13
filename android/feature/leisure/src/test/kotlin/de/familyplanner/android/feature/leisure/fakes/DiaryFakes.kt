package de.familyplanner.android.feature.leisure.fakes

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntry
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRating
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRepository
import de.familyplanner.android.feature.leisure.domain.diary.Mood
import kotlinx.coroutines.CompletableDeferred
import java.time.LocalDate

// Test-Baustein: jeder Wert hat eine Vorgabe.
@Suppress("LongParameterList")
fun diaryEntry(
    id: String,
    title: String = "Kletterhalle",
    day: LocalDate = today,
    activityId: String? = "x",
    ideaId: String? = "i-1",
    participantIds: List<String> = listOf("p-1", "c-1"),
    ratings: List<DiaryRating> = emptyList(),
) = DiaryEntry(id, activityId, ideaId, title, "🧗", Schedule(day, null, null, null), participantIds, ratings)

/** Merkt sich Aufrufe; [failure] lässt Schreibzugriffe scheitern, [listFailure] das Lesen. */
class FakeDiaryRepository(
    var entries: List<DiaryEntry> = emptyList(),
) : DiaryRepository {
    var failure: AppError? = null
    var listFailure: AppError? = null
    val calls = mutableListOf<String>()

    /** Hält den nächsten Abruf eines Eintrags an; er liefert den Stand von vor dem Warten. */
    var getGate: CompletableDeferred<Unit>? = null

    /** Hält das nächste Erledigen an. */
    var completeGate: CompletableDeferred<Unit>? = null

    override suspend fun list(): ApiResult<List<DiaryEntry>> {
        calls += "list"
        return listFailure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(entries)
    }

    override suspend fun get(entryId: String): ApiResult<DiaryEntry> {
        calls += "get $entryId"
        val found = entries.firstOrNull { it.id == entryId }
        getGate?.also { getGate = null }?.await()
        return listFailure?.let { ApiResult.Failure(it) }
            ?: found?.let { ApiResult.Success(it) }
            ?: ApiResult.Failure(AppError.NotFound)
    }

    override suspend fun complete(
        activityId: String,
        participantIds: List<String>,
    ): ApiResult<DiaryEntry> {
        completeGate?.also { completeGate = null }?.await()
        return write("complete $activityId $participantIds") {
            diaryEntry("new", activityId = activityId, participantIds = participantIds).also { entries = listOf(it) + entries }
        }
    }

    override suspend fun rate(
        entryId: String,
        mood: Mood,
        comment: String?,
    ): ApiResult<DiaryEntry> =
        write("rate $entryId $mood $comment") {
            val current = entries.firstOrNull { it.id == entryId } ?: diaryEntry(entryId)
            val others = current.ratings.filterNot { it.memberId == "p-1" }
            current.copy(ratings = others + DiaryRating("p-1", mood, comment)).also { rated ->
                entries = entries.map { if (it.id == entryId) rated else it }
            }
        }

    override suspend fun delete(entryId: String): ApiResult<Unit> =
        write("delete $entryId") { entries = entries.filterNot { it.id == entryId } }

    private fun <T> write(
        call: String,
        change: () -> T,
    ): ApiResult<T> {
        calls += call
        return failure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(change())
    }
}
