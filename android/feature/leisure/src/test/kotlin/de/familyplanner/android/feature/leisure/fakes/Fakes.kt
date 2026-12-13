package de.familyplanner.android.feature.leisure.fakes

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.map
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.Session
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDraft
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.IdeaNoticeStore
import de.familyplanner.android.feature.leisure.domain.IdeaNotifier
import de.familyplanner.android.feature.leisure.domain.IdeaRepository
import de.familyplanner.android.feature.leisure.domain.IdeaSetting
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.LeisureSync
import de.familyplanner.android.feature.leisure.domain.MemberDirectory
import de.familyplanner.android.feature.leisure.domain.notice.IdeaNotice
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

val noon: Instant = Instant.parse("2026-12-12T12:00:00Z")
val parentSession = Session("tok", "p-1", "Anna", Role.PARENT, "d")
val childSession = Session("tok", "c-1", "Ben", Role.CHILD, "d")
val memberNames = mapOf("p-1" to "Anna", "c-1" to "Ben", "c-2" to "Lea")
const val VERSION = "2026-12-12T10:00:00.120Z"

// Test-Baustein: jeder Wert hat eine Vorgabe.
@Suppress("LongParameterList")
fun idea(
    id: String,
    title: String = "Kletterhalle",
    status: IdeaStatus = IdeaStatus.APPROVED,
    authorId: String = "c-1",
    voterIds: List<String> = emptyList(),
    setting: IdeaSetting? = null,
    cost: IdeaCost? = null,
    duration: IdeaDuration? = null,
    createdAt: Instant = noon,
    reason: String? = null,
    decidedAt: Instant? = if (status == IdeaStatus.PENDING) null else noon,
    note: String? = null,
    link: String? = null,
) = Idea(id, title, "🧗", note, link, setting, cost, duration, status, reason, authorId, voterIds, createdAt, VERSION, decidedAt)

/** Merkt sich Aufrufe; [failure] lässt Schreibzugriffe scheitern, [listFailure] das Lesen. */
class FakeIdeaRepository(
    var ideas: List<Idea> = emptyList(),
) : IdeaRepository {
    var failure: AppError? = null
    var listFailure: AppError? = null
    val calls = mutableListOf<String>()
    var savedDraft: IdeaDraft? = null

    /** Hält den nächsten Ladevorgang an, bis das Tor geöffnet wird; er liefert den Stand von vor dem Warten. */
    var listGate: CompletableDeferred<Unit>? = null

    override suspend fun list(): ApiResult<List<Idea>> {
        calls += "list"
        val seen = ideas
        listGate?.also { listGate = null }?.await()
        return listFailure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(seen)
    }

    override suspend fun get(ideaId: String): ApiResult<Idea> {
        calls += "get $ideaId"
        val found = ideas.firstOrNull { it.id == ideaId }
        return listFailure?.let { ApiResult.Failure(it) }
            ?: found?.let { ApiResult.Success(it) }
            ?: ApiResult.Failure(AppError.NotFound)
    }

    override suspend fun create(draft: IdeaDraft): ApiResult<Idea> {
        savedDraft = draft
        return write("create", idea("new"))
    }

    override suspend fun update(
        ideaId: String,
        draft: IdeaDraft,
    ): ApiResult<Idea> {
        savedDraft = draft
        return write("update $ideaId", idea(ideaId))
    }

    override suspend fun delete(ideaId: String): ApiResult<Unit> {
        calls += "delete $ideaId"
        return failure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(Unit)
    }

    override suspend fun approve(
        ideaId: String,
        seenVersion: String,
    ) = write("approve $ideaId $seenVersion", idea(ideaId))

    override suspend fun reject(
        ideaId: String,
        seenVersion: String,
        reason: String,
    ) = write("reject $ideaId $seenVersion $reason", idea(ideaId, status = IdeaStatus.REJECTED))

    override suspend fun vote(ideaId: String) = write("vote $ideaId", voted(ideaId) { it + "c-1" })

    override suspend fun unvote(ideaId: String) = write("unvote $ideaId", voted(ideaId) { it - "c-1" })

    private fun voted(
        ideaId: String,
        change: (List<String>) -> List<String>,
    ): Idea {
        val current = ideas.firstOrNull { it.id == ideaId } ?: idea(ideaId)
        return current.copy(voterIds = change(current.voterIds))
    }

    private fun write(
        call: String,
        result: Idea,
    ): ApiResult<Idea> {
        calls += call
        failure?.let { return ApiResult.Failure(it) }
        ideas = ideas.map { if (it.id == result.id) result else it }
        return ApiResult.Success(result)
    }
}

class FakeMemberDirectory(
    var result: ApiResult<Map<String, String>> = ApiResult.Success(memberNames),
) : MemberDirectory {
    override suspend fun members() = result.map { it.toList() }
}

class FakeLeisureSync : LeisureSync {
    var requested = 0

    override fun requestNow() {
        requested++
    }

    override fun schedulePeriodic() = Unit
}

class FakeIdeaNotifier : IdeaNotifier {
    val notices = mutableListOf<IdeaNotice>()

    override fun announce(notice: IdeaNotice) {
        notices += notice
    }
}

class InMemoryIdeaNoticeStore(
    initial: Pair<String, IdeaSnapshot>? = null,
) : IdeaNoticeStore {
    val state = MutableStateFlow(initial)

    override suspend fun read(memberId: String) = state.value?.takeIf { it.first == memberId }?.second

    override suspend fun write(
        memberId: String,
        snapshot: IdeaSnapshot,
    ) {
        state.value = memberId to snapshot
    }

    override suspend fun clear() {
        state.value = null
    }

    override fun observe(): Flow<Pair<String, IdeaSnapshot>?> = state
}
