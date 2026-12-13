package de.familyplanner.android.feature.leisure.fakes

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNoticeStore
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNotifier
import de.familyplanner.android.feature.leisure.domain.activity.ActivityRepository
import de.familyplanner.android.feature.leisure.domain.activity.ActivityStatus
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivityNotice
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivitySnapshot
import kotlinx.coroutines.CompletableDeferred
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

val clock: Clock = Clock.fixed(noon, BerlinZone)

/** Heute (`noon`) ist ein Samstag. */
val today: LocalDate = LocalDate.of(2026, 12, 12)
val nextWeek: LocalDate = today.plusDays(7)

// Test-Baustein: jeder Wert hat eine Vorgabe.
@Suppress("LongParameterList")
fun activity(
    id: String,
    ideaId: String = "i-1",
    day: LocalDate = nextWeek,
    time: LocalTime? = null,
    participantIds: List<String> = listOf("p-1", "c-1"),
    status: ActivityStatus = ActivityStatus.PLANNED,
    diaryEntryId: String? = null,
) = Activity(id, ideaId, "Kletterhalle", "🧗", Schedule(day, time, null, null), participantIds, status, diaryEntryId)

/** Merkt sich Aufrufe; [failure] lässt Schreibzugriffe scheitern, [listFailure] das Lesen. */
class FakeActivityRepository(
    var activities: List<Activity> = emptyList(),
) : ActivityRepository {
    var failure: AppError? = null
    var listFailure: AppError? = null
    val calls = mutableListOf<String>()
    var savedDraft: ScheduleDraft? = null
    var due: List<Activity> = emptyList()
    var dueFailure: AppError? = null

    /** Hält den nächsten Ladevorgang an, bis das Tor geöffnet wird; er liefert den Stand von vor dem Warten. */
    var listGate: CompletableDeferred<Unit>? = null

    override suspend fun list(): ApiResult<List<Activity>> {
        calls += "list"
        val seen = activities
        listGate?.also { listGate = null }?.await()
        return listFailure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(seen)
    }

    override suspend fun due(): ApiResult<List<Activity>> {
        calls += "due"
        return dueFailure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(due)
    }

    override suspend fun plan(
        ideaId: String,
        draft: ScheduleDraft,
    ): ApiResult<Activity> {
        savedDraft = draft
        return write("plan $ideaId", activity("new", ideaId))
    }

    override suspend fun reschedule(
        activityId: String,
        draft: ScheduleDraft,
    ): ApiResult<Activity> {
        savedDraft = draft
        return write("reschedule $activityId", activity(activityId, day = draft.startDate))
    }

    override suspend fun cancel(activityId: String): ApiResult<Activity> {
        val result = write("cancel $activityId", activity(activityId, status = ActivityStatus.CANCELLED))
        // Wie der Server: die nächste Liste zeigt den Termin als abgesagt.
        if (result is ApiResult.Success) {
            activities = activities.map { if (it.id == activityId) it.copy(status = ActivityStatus.CANCELLED) else it }
        }
        return result
    }

    private fun write(
        call: String,
        result: Activity,
    ): ApiResult<Activity> {
        calls += call
        return failure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(result)
    }
}

class InMemoryActivityNoticeStore(
    var stored: Pair<String, ActivitySnapshot>? = null,
) : ActivityNoticeStore {
    override suspend fun read(memberId: String) = stored?.takeIf { it.first == memberId }?.second

    override suspend fun write(
        memberId: String,
        snapshot: ActivitySnapshot,
    ) {
        stored = memberId to snapshot
    }

    override suspend fun clear() {
        stored = null
    }
}

class FakeActivityNotifier : ActivityNotifier {
    val notices = mutableListOf<ActivityNotice>()

    override fun announce(notice: ActivityNotice) {
        notices += notice
    }
}
