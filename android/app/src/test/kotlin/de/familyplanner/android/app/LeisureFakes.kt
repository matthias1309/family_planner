package de.familyplanner.android.app

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaDraft
import de.familyplanner.android.feature.leisure.domain.IdeaNoticeStore
import de.familyplanner.android.feature.leisure.domain.IdeaRepository
import de.familyplanner.android.feature.leisure.domain.LeisureSync
import de.familyplanner.android.feature.leisure.domain.LoadIdeaBoardUseCase
import de.familyplanner.android.feature.leisure.domain.MemberDirectory
import de.familyplanner.android.feature.leisure.domain.ReviewIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.VoteIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityRepository
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import de.familyplanner.android.feature.leisure.ui.list.IdeaListViewModel
import kotlinx.coroutines.flow.MutableStateFlow

/** Die Navigationstests brauchen keine Ideen: leere Liste, keine Aktionen. */
private object EmptyIdeaRepository : IdeaRepository {
    private val missing = ApiResult.Failure(AppError.NotFound)

    override suspend fun list() = ApiResult.Success(emptyList<Idea>())

    override suspend fun get(ideaId: String) = missing

    override suspend fun create(draft: IdeaDraft) = missing

    override suspend fun update(
        ideaId: String,
        draft: IdeaDraft,
    ) = missing

    override suspend fun delete(ideaId: String) = missing

    override suspend fun approve(
        ideaId: String,
        seenVersion: String,
    ) = missing

    override suspend fun reject(
        ideaId: String,
        seenVersion: String,
        reason: String,
    ) = missing

    override suspend fun vote(ideaId: String) = missing

    override suspend fun unvote(ideaId: String) = missing
}

private object EmptyActivityRepository : ActivityRepository {
    private val missing = ApiResult.Failure(AppError.NotFound)

    override suspend fun list() = ApiResult.Success(emptyList<Activity>())

    override suspend fun due() = missing

    override suspend fun plan(
        ideaId: String,
        draft: ScheduleDraft,
    ) = missing

    override suspend fun reschedule(
        activityId: String,
        draft: ScheduleDraft,
    ) = missing

    override suspend fun cancel(activityId: String) = missing
}

class MemoryIdeaNoticeStore : IdeaNoticeStore {
    val state = MutableStateFlow<Pair<String, IdeaSnapshot>?>(null)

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

    override fun observe() = state
}

private object NoLeisureSync : LeisureSync {
    override fun requestNow() = Unit

    override fun schedulePeriodic() = Unit
}

fun ideaListViewModel(sessions: SessionStore): IdeaListViewModel {
    val members =
        object : MemberDirectory {
            override suspend fun members() = ApiResult.Success(emptyList<Pair<String, String>>())
        }
    return IdeaListViewModel(
        sessions,
        LoadIdeaBoardUseCase(EmptyIdeaRepository, members, EmptyActivityRepository),
        ReviewIdeaUseCase(EmptyIdeaRepository, NoLeisureSync),
        VoteIdeaUseCase(EmptyIdeaRepository),
    )
}
