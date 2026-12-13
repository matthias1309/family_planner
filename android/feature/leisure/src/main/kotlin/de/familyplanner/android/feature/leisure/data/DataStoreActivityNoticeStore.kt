package de.familyplanner.android.feature.leisure.data

import android.util.Log
import androidx.datastore.core.DataStore
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNoticeStore
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivitySnapshot
import kotlinx.coroutines.flow.first
import java.io.IOException

private const val TAG = "DataStoreActivityNotices"

class DataStoreActivityNoticeStore(
    private val dataStore: DataStore<StoredActivityNotices>,
) : ActivityNoticeStore {
    override suspend fun read(memberId: String): ActivitySnapshot? =
        try {
            dataStore.data
                .first()
                .toDomain()
                ?.takeIf { it.first == memberId }
                ?.second
        } catch (e: IOException) {
            Log.w(TAG, "Activity notice store unreadable", e)
            null
        }

    override suspend fun write(
        memberId: String,
        snapshot: ActivitySnapshot,
    ) {
        try {
            dataStore.updateData { snapshot.toStored(memberId) }
        } catch (e: IOException) {
            Log.w(TAG, "Activity notice store not written", e)
        }
    }

    override suspend fun clear() {
        try {
            dataStore.updateData { StoredActivityNotices() }
        } catch (e: IOException) {
            Log.w(TAG, "Activity notice store not cleared", e)
        }
    }
}
