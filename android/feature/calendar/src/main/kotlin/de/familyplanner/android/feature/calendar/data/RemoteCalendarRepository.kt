package de.familyplanner.android.feature.calendar.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.apiCall
import de.familyplanner.android.core.data.apiCallNoContent
import de.familyplanner.android.core.data.mapAllOrNull
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.CalendarRepository
import de.familyplanner.android.feature.calendar.domain.CalendarWindow
import de.familyplanner.android.feature.calendar.domain.EntryDraft
import de.familyplanner.api.client.CalendarApi
import de.familyplanner.api.model.CalendarEntryResponse
import kotlinx.serialization.json.Json
import retrofit2.Response

class RemoteCalendarRepository(
    private val api: CalendarApi,
    private val json: Json,
) : CalendarRepository {
    override suspend fun list(window: CalendarWindow): ApiResult<List<CalendarEntry>> =
        apiCall(json, { api.listCalendarEntries(window.from.toString(), window.to.toString()) }) { response ->
            response.data?.mapAllOrNull { it.toDomain() }
        }

    override suspend fun get(entryId: String) = entry { api.getCalendarEntry(entryId) }

    override suspend fun create(draft: EntryDraft) = entry { api.createCalendarEntry(draft.toInput()) }

    override suspend fun update(
        entryId: String,
        draft: EntryDraft,
    ) = entry { api.updateCalendarEntry(entryId, draft.toInput()) }

    override suspend fun delete(entryId: String): ApiResult<Unit> = apiCallNoContent(json) { api.deleteCalendarEntry(entryId) }

    private suspend fun entry(call: suspend () -> Response<CalendarEntryResponse>): ApiResult<CalendarEntry> =
        apiCall(json, call) { it.data?.toDomain() }
}
