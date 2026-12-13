package de.familyplanner.android.feature.leisure.domain

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.map
import de.familyplanner.android.feature.leisure.domain.notice.IdeaNotice
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import kotlinx.coroutines.flow.Flow

interface IdeaRepository {
    suspend fun list(): ApiResult<List<Idea>>

    suspend fun get(ideaId: String): ApiResult<Idea>

    suspend fun create(draft: IdeaDraft): ApiResult<Idea>

    suspend fun update(
        ideaId: String,
        draft: IdeaDraft,
    ): ApiResult<Idea>

    suspend fun delete(ideaId: String): ApiResult<Unit>

    /** [seenVersion]: `Idea.version`, unverändert. */
    suspend fun approve(
        ideaId: String,
        seenVersion: String,
    ): ApiResult<Idea>

    suspend fun reject(
        ideaId: String,
        seenVersion: String,
        reason: String,
    ): ApiResult<Idea>

    suspend fun vote(ideaId: String): ApiResult<Idea>

    suspend fun unvote(ideaId: String): ApiResult<Idea>
}

/** Alle Mitglieder. */
interface MemberDirectory {
    /** memberId und Name, in der Reihenfolge der Mitgliederliste. */
    suspend fun members(): ApiResult<List<Pair<String, String>>>

    /** memberId → Name. */
    suspend fun names(): ApiResult<Map<String, String>> = members().map { it.toMap() }
}

/** Abgleich-Stand der Ideen-Hinweise (ADR-0013). */
interface IdeaNoticeStore {
    suspend fun read(memberId: String): IdeaSnapshot?

    suspend fun write(
        memberId: String,
        snapshot: IdeaSnapshot,
    )

    suspend fun clear()

    /** Besitzer und Stand für die Zahl an der Leiste; `null` ohne Stand. */
    fun observe(): Flow<Pair<String, IdeaSnapshot>?>
}

interface IdeaNotifier {
    fun announce(notice: IdeaNotice)
}

interface LeisureSync {
    fun requestNow()

    fun schedulePeriodic()
}
