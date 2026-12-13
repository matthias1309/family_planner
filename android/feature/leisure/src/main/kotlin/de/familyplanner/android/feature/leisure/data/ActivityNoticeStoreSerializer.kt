package de.familyplanner.android.feature.leisure.data

import android.util.Log
import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

private const val TAG = "ActivityNoticeSerializer"

/** JSON-Datei; unlesbar oder unbekannte Version gilt als leer (ADR-0013). */
class ActivityNoticeStoreSerializer(
    private val json: Json,
) : Serializer<StoredActivityNotices> {
    override val defaultValue: StoredActivityNotices = StoredActivityNotices()

    override suspend fun readFrom(input: InputStream): StoredActivityNotices {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return defaultValue
        return try {
            json
                .decodeFromString<StoredActivityNotices>(bytes.decodeToString())
                .takeIf { it.version == ACTIVITY_NOTICE_STORE_VERSION } ?: defaultValue
        } catch (e: SerializationException) {
            Log.w(TAG, "Activity notice store is malformed, starting empty", e)
            defaultValue
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Activity notice store is malformed, starting empty", e)
            defaultValue
        }
    }

    override suspend fun writeTo(
        t: StoredActivityNotices,
        output: OutputStream,
    ) {
        output.write(json.encodeToString(StoredActivityNotices.serializer(), t).encodeToByteArray())
    }
}
