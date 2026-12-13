package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.apiCall
import de.familyplanner.android.feature.leisure.domain.MemberDirectory
import de.familyplanner.api.client.MembersApi
import kotlinx.serialization.json.Json

class RemoteMemberDirectory(
    private val api: MembersApi,
    private val json: Json,
) : MemberDirectory {
    override suspend fun members(): ApiResult<List<Pair<String, String>>> =
        apiCall(json, { api.listMembers() }) { response -> response.data?.map { it.id to it.name } }
}
