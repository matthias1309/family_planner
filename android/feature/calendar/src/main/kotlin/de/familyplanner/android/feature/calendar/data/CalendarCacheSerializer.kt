package de.familyplanner.android.feature.calendar.data

import android.util.Log
import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

private const val TAG = "CalendarCacheSerializer"

/** JSON-Datei; unlesbar oder unbekannte Version gilt als leer (ADR-0011). */
class CalendarCacheSerializer(
    private val json: Json,
) : Serializer<StoredCalendar> {
    override val defaultValue: StoredCalendar = StoredCalendar()

    override suspend fun readFrom(input: InputStream): StoredCalendar {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return defaultValue
        return try {
            json.decodeFromString<StoredCalendar>(bytes.decodeToString()).takeIf { it.version == CALENDAR_CACHE_VERSION }
                ?: defaultValue
        } catch (e: SerializationException) {
            Log.w(TAG, "Calendar cache is malformed, starting empty", e)
            defaultValue
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Calendar cache is malformed, starting empty", e)
            defaultValue
        }
    }

    override suspend fun writeTo(
        t: StoredCalendar,
        output: OutputStream,
    ) {
        output.write(json.encodeToString(StoredCalendar.serializer(), t).encodeToByteArray())
    }
}
