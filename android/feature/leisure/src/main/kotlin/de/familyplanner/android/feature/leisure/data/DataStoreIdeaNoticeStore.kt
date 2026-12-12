package de.familyplanner.android.feature.leisure.data

import android.util.Log
import androidx.datastore.core.DataStore
import de.familyplanner.android.feature.leisure.domain.IdeaNoticeStore
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val TAG = "DataStoreIdeaNoticeStore"

class DataStoreIdeaNoticeStore(
    private val dataStore: DataStore<StoredIdeaNotices>,
) : IdeaNoticeStore {
    override suspend fun read(memberId: String): IdeaSnapshot? =
        observe()
            .first()
            ?.takeIf { it.first == memberId }
            ?.second

    override fun observe(): Flow<Pair<String, IdeaSnapshot>?> =
        dataStore.data
            .map { it.toDomain() }
            .catch { error ->
                if (error !is IOException) throw error
                Log.w(TAG, "Idea notice store unreadable", error)
                emit(null)
            }

    override suspend fun write(
        memberId: String,
        snapshot: IdeaSnapshot,
    ) {
        try {
            dataStore.updateData { snapshot.toStored(memberId) }
        } catch (e: IOException) {
            Log.w(TAG, "Idea notice store not written", e)
        }
    }

    override suspend fun clear() {
        try {
            dataStore.updateData { StoredIdeaNotices() }
        } catch (e: IOException) {
            Log.w(TAG, "Idea notice store not cleared", e)
        }
    }
}
