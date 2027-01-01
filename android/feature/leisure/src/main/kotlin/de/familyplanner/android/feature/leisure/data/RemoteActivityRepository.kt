package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.apiCall
import de.familyplanner.android.core.data.mapAllOrNull
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityRepository
import de.familyplanner.api.client.LeisureApi
import de.familyplanner.api.model.ActivityResponse
import kotlinx.serialization.json.Json
import retrofit2.Response

class RemoteActivityRepository(
    private val api: LeisureApi,
    private val json: Json,
) : ActivityRepository {
    override suspend fun list(): ApiResult<List<Activity>> =
        apiCall(json, { api.listActivities() }) { response -> response.data?.mapAllOrNull { it.toDomain() } }

    override suspend fun due(): ApiResult<List<Activity>> =
        apiCall(json, { api.listDueActivities() }) { response -> response.data?.mapAllOrNull { it.toDomain() } }

    override suspend fun plan(
        ideaId: String,
        draft: ScheduleDraft,
    ) = activity { api.planActivity(ideaId, draft.toActivityInput()) }

    override suspend fun reschedule(
        activityId: String,
        draft: ScheduleDraft,
    ) = activity { api.rescheduleActivity(activityId, draft.toActivityInput()) }

    override suspend fun cancel(activityId: String) = activity { api.cancelActivity(activityId) }

    private suspend fun activity(call: suspend () -> Response<ActivityResponse>): ApiResult<Activity> =
        apiCall(json, call) { it.data?.toDomain() }
}
