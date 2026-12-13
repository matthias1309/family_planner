package de.familyplanner.android.feature.leisure.domain.diary

import de.familyplanner.android.core.data.ApiResult

interface DiaryRepository {
    /** Neueste zuerst. */
    suspend fun list(): ApiResult<List<DiaryEntry>>

    suspend fun get(entryId: String): ApiResult<DiaryEntry>

    suspend fun complete(
        activityId: String,
        participantIds: List<String>,
    ): ApiResult<DiaryEntry>

    /** Ersetzt die eigene Bewertung. */
    suspend fun rate(
        entryId: String,
        mood: Mood,
        comment: String?,
    ): ApiResult<DiaryEntry>

    suspend fun delete(entryId: String): ApiResult<Unit>
}
