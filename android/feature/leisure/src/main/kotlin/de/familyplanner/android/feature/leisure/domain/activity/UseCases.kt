package de.familyplanner.android.feature.leisure.domain.activity

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.core.ui.schedule.validateSchedule
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

// Nicht abbrechbar: Wer die Seite verlässt, darf die eigene Änderung trotzdem nicht gemeldet bekommen.
private suspend fun SyncActivityNoticesUseCase.recording(change: suspend () -> ApiResult<Activity>): ApiResult<Activity> =
    withContext(NonCancellable) {
        change().also { if (it is ApiResult.Success) recordOwn(it.data) }
    }

class PlanActivityUseCase(
    private val repository: ActivityRepository,
    private val sync: SyncActivityNoticesUseCase,
) {
    suspend operator fun invoke(
        ideaId: String,
        draft: ScheduleDraft,
    ): ApiResult<Activity> {
        validateSchedule(draft)?.let { return ApiResult.Failure(it) }
        return sync.recording { repository.plan(ideaId, draft) }
    }
}

class RescheduleActivityUseCase(
    private val repository: ActivityRepository,
    private val sync: SyncActivityNoticesUseCase,
) {
    suspend operator fun invoke(
        activityId: String,
        draft: ScheduleDraft,
    ): ApiResult<Activity> {
        validateSchedule(draft)?.let { return ApiResult.Failure(it) }
        return sync.recording { repository.reschedule(activityId, draft) }
    }
}

class CancelActivityUseCase(
    private val repository: ActivityRepository,
    private val sync: SyncActivityNoticesUseCase,
) {
    suspend operator fun invoke(activityId: String): ApiResult<Activity> = sync.recording { repository.cancel(activityId) }
}

/** Einplanen und Verschieben (ein Formular). */
class ActivityActions(
    val plan: PlanActivityUseCase,
    val reschedule: RescheduleActivityUseCase,
)
