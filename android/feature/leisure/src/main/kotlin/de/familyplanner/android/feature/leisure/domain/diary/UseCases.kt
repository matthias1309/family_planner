package de.familyplanner.android.feature.leisure.domain.diary

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.map
import de.familyplanner.android.feature.leisure.domain.MemberDirectory
import de.familyplanner.android.feature.leisure.domain.activity.ActivityRepository
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.domain.namesOrEmpty
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class LoadDiaryUseCase(
    private val diary: DiaryRepository,
    private val activities: ActivityRepository,
    private val members: MemberDirectory,
) {
    /** Kinder rufen die offenen Termine nicht ab (der Server antwortet 403). */
    suspend operator fun invoke(isParent: Boolean): ApiResult<DiaryBoard> =
        coroutineScope {
            val entries = async { diary.list() }
            val all = async { members.members() }
            val open = async { if (isParent) activities.due() else ApiResult.Success(emptyList()) }
            val loadedMembers = (all.await() as? ApiResult.Success)?.data.orEmpty()
            val due = open.await()
            entries.await().map {
                DiaryBoard(
                    entries = it,
                    due = (due as? ApiResult.Success)?.data.orEmpty(),
                    dueError = (due as? ApiResult.Failure)?.error,
                    members = loadedMembers,
                )
            }
        }
}

class LoadDiaryEntryUseCase(
    private val diary: DiaryRepository,
    private val members: MemberDirectory,
) {
    suspend operator fun invoke(entryId: String): ApiResult<DiaryEntryDetail> =
        coroutineScope {
            val entry = async { diary.get(entryId) }
            val names = async { members.namesOrEmpty() }
            val loadedNames = names.await()
            entry.await().map { DiaryEntryDetail(it, loadedNames) }
        }
}

class CompleteActivityUseCase(
    private val diary: DiaryRepository,
    private val sync: SyncActivityNoticesUseCase,
) {
    suspend operator fun invoke(
        activityId: String,
        participantIds: List<String>,
    ): ApiResult<DiaryEntry> {
        validateCompletion(participantIds)?.let { return ApiResult.Failure(it) }
        // Nicht abbrechbar: Wer die Seite verlässt, darf trotzdem keine „abgesagt“-Meldung bekommen.
        return withContext(NonCancellable) {
            diary.complete(activityId, participantIds).also { if (it is ApiResult.Success) sync.recordCompleted(activityId) }
        }
    }
}

class RateDiaryEntryUseCase(
    private val diary: DiaryRepository,
) {
    suspend operator fun invoke(
        entryId: String,
        mood: Mood?,
        comment: String,
    ): ApiResult<DiaryEntry> {
        validateRating(mood, comment)?.let { return ApiResult.Failure(it) }
        return diary.rate(entryId, checkNotNull(mood), comment.trim().ifEmpty { null })
    }
}

class DeleteDiaryEntryUseCase(
    private val diary: DiaryRepository,
) {
    suspend operator fun invoke(entryId: String): ApiResult<Unit> = diary.delete(entryId)
}
