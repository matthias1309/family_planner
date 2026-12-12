package de.familyplanner.android.feature.leisure.data

import android.util.Log
import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

private const val TAG = "IdeaNoticeStoreSerializer"

/** JSON-Datei; unlesbar oder unbekannte Version gilt als leer (ADR-0013). */
class IdeaNoticeStoreSerializer(
    private val json: Json,
) : Serializer<StoredIdeaNotices> {
    override val defaultValue: StoredIdeaNotices = StoredIdeaNotices()

    override suspend fun readFrom(input: InputStream): StoredIdeaNotices {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return defaultValue
        return try {
            json.decodeFromString<StoredIdeaNotices>(bytes.decodeToString()).takeIf { it.version == IDEA_NOTICE_STORE_VERSION }
                ?: defaultValue
        } catch (e: SerializationException) {
            Log.w(TAG, "Idea notice store is malformed, starting empty", e)
            defaultValue
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Idea notice store is malformed, starting empty", e)
            defaultValue
        }
    }

    override suspend fun writeTo(
        t: StoredIdeaNotices,
        output: OutputStream,
    ) {
        output.write(json.encodeToString(StoredIdeaNotices.serializer(), t).encodeToByteArray())
    }
}
