package de.familyplanner.android.feature.calendar.data

import android.util.Log
import androidx.datastore.core.DataStore
import de.familyplanner.android.feature.calendar.domain.CalendarCache
import de.familyplanner.android.feature.calendar.domain.CalendarSnapshot
import kotlinx.coroutines.flow.first
import java.io.IOException

private const val TAG = "DataStoreCalendarCache"

class DataStoreCalendarCache(
    private val dataStore: DataStore<StoredCalendar>,
) : CalendarCache {
    override suspend fun read(memberId: String): CalendarSnapshot? =
        try {
            dataStore.data
                .first()
                .toDomain()
                ?.takeIf { it.first == memberId }
                ?.second
        } catch (e: IOException) {
            Log.w(TAG, "Calendar cache unreadable", e)
            null
        }

    override suspend fun write(
        memberId: String,
        snapshot: CalendarSnapshot,
    ) {
        try {
            dataStore.updateData { snapshot.toStored(memberId) }
        } catch (e: IOException) {
            Log.w(TAG, "Calendar cache not written", e)
        }
    }

    override suspend fun update(
        memberId: String,
        change: (CalendarSnapshot) -> CalendarSnapshot,
    ) {
        try {
            dataStore.updateData { stored ->
                val cached = stored.toDomain()
                if (cached?.first == memberId) change(cached.second).toStored(memberId) else stored
            }
        } catch (e: IOException) {
            Log.w(TAG, "Calendar cache not updated", e)
        }
    }

    override suspend fun clear() {
        try {
            dataStore.updateData { StoredCalendar() }
        } catch (e: IOException) {
            Log.w(TAG, "Calendar cache not cleared", e)
        }
    }
}
