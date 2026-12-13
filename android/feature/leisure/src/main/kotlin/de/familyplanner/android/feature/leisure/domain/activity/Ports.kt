package de.familyplanner.android.feature.leisure.domain.activity

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivityNotice
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivitySnapshot

interface ActivityRepository {
    /** Termine mit letztem Tag ab heute, auch abgesagte. */
    suspend fun list(): ApiResult<List<Activity>>

    /** Fällige, noch nicht erledigte Termine; nur für Eltern (REQ-LEIS-020). */
    suspend fun due(): ApiResult<List<Activity>>

    suspend fun plan(
        ideaId: String,
        draft: ScheduleDraft,
    ): ApiResult<Activity>

    suspend fun reschedule(
        activityId: String,
        draft: ScheduleDraft,
    ): ApiResult<Activity>

    suspend fun cancel(activityId: String): ApiResult<Activity>
}

/** Abgleich-Stand der Termin-Hinweise (ADR-0013). */
interface ActivityNoticeStore {
    suspend fun read(memberId: String): ActivitySnapshot?

    suspend fun write(
        memberId: String,
        snapshot: ActivitySnapshot,
    )

    suspend fun clear()
}

interface ActivityNotifier {
    fun announce(notice: ActivityNotice)
}
