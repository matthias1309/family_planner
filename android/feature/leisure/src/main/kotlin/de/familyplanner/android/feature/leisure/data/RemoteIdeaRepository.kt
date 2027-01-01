package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.apiCall
import de.familyplanner.android.core.data.apiCallNoContent
import de.familyplanner.android.core.data.mapAllOrNull
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaDraft
import de.familyplanner.android.feature.leisure.domain.IdeaRepository
import de.familyplanner.api.client.LeisureApi
import de.familyplanner.api.model.ApproveIdeaRequest
import de.familyplanner.api.model.IdeaResponse
import de.familyplanner.api.model.RejectIdeaRequest
import kotlinx.serialization.json.Json
import retrofit2.Response

class RemoteIdeaRepository(
    private val api: LeisureApi,
    private val json: Json,
) : IdeaRepository {
    override suspend fun list(): ApiResult<List<Idea>> =
        apiCall(json, { api.listIdeas() }) { response -> response.data?.mapAllOrNull { it.toDomain() } }

    override suspend fun get(ideaId: String) = idea { api.getIdea(ideaId) }

    override suspend fun create(draft: IdeaDraft) = idea { api.createIdea(draft.toInput()) }

    override suspend fun update(
        ideaId: String,
        draft: IdeaDraft,
    ) = idea { api.updateIdea(ideaId, draft.toInput()) }

    override suspend fun delete(ideaId: String): ApiResult<Unit> = apiCallNoContent(json) { api.deleteIdea(ideaId) }

    override suspend fun approve(
        ideaId: String,
        seenVersion: String,
    ) = idea { api.approveIdea(ideaId, ApproveIdeaRequest(updatedAt = seenVersion)) }

    override suspend fun reject(
        ideaId: String,
        seenVersion: String,
        reason: String,
    ) = idea { api.rejectIdea(ideaId, RejectIdeaRequest(reason = reason, updatedAt = seenVersion)) }

    override suspend fun vote(ideaId: String) = idea { api.voteIdea(ideaId) }

    override suspend fun unvote(ideaId: String) = idea { api.unvoteIdea(ideaId) }

    private suspend fun idea(call: suspend () -> Response<IdeaResponse>): ApiResult<Idea> = apiCall(json, call) { it.data?.toDomain() }
}
