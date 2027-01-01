package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.apiCall
import de.familyplanner.android.core.data.apiCallNoContent
import de.familyplanner.android.core.data.mapAllOrNull
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntry
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRepository
import de.familyplanner.android.feature.leisure.domain.diary.Mood
import de.familyplanner.api.client.LeisureApi
import de.familyplanner.api.model.CompleteActivityRequest
import de.familyplanner.api.model.DiaryEntryResponse
import de.familyplanner.api.model.RateDiaryEntryRequest
import kotlinx.serialization.json.Json
import retrofit2.Response

class RemoteDiaryRepository(
    private val api: LeisureApi,
    private val json: Json,
) : DiaryRepository {
    override suspend fun list(): ApiResult<List<DiaryEntry>> =
        apiCall(json, { api.listDiaryEntries() }) { response -> response.data?.mapAllOrNull { it.toDomain() } }

    override suspend fun get(entryId: String) = entry { api.getDiaryEntry(entryId) }

    override suspend fun complete(
        activityId: String,
        participantIds: List<String>,
    ) = entry { api.completeActivity(activityId, CompleteActivityRequest(participantIds)) }

    override suspend fun rate(
        entryId: String,
        mood: Mood,
        comment: String?,
    ) = entry { api.rateDiaryEntry(entryId, RateDiaryEntryRequest(mood = mood.toApi(), comment = comment)) }

    override suspend fun delete(entryId: String): ApiResult<Unit> = apiCallNoContent(json) { api.deleteDiaryEntry(entryId) }

    private suspend fun entry(call: suspend () -> Response<DiaryEntryResponse>): ApiResult<DiaryEntry> =
        apiCall(json, call) { it.data?.toDomain() }
}
