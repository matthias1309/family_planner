package de.familyplanner.android.feature.calendar.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.apiCall
import de.familyplanner.android.feature.calendar.domain.MemberDirectory
import de.familyplanner.android.feature.calendar.domain.Members
import de.familyplanner.api.client.MembersApi
import kotlinx.serialization.json.Json

class RemoteMemberDirectory(
    private val api: MembersApi,
    private val json: Json,
) : MemberDirectory {
    override suspend fun members(): ApiResult<Members> =
        apiCall(json, { api.listMembers() }) { response -> response.data?.map { it.id to it.name } }
}
