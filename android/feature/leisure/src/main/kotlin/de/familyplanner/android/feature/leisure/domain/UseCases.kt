package de.familyplanner.android.feature.leisure.domain

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.map
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityRepository
import de.familyplanner.android.feature.leisure.domain.activity.nextActivities
import de.familyplanner.android.feature.leisure.domain.activity.plannedFor
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

// Ohne Mitgliederliste fehlen nur die Namen (Fallback im UI).
internal suspend fun MemberDirectory.namesOrEmpty(): Map<String, String> = (names() as? ApiResult.Success)?.data.orEmpty()

// Ohne Aktivitäten fehlen nur die Termine; die Ideen bleiben nutzbar.
private suspend fun ActivityRepository.listOrEmpty(): List<Activity> = (list() as? ApiResult.Success)?.data.orEmpty()

class LoadIdeaBoardUseCase(
    private val repository: IdeaRepository,
    private val members: MemberDirectory,
    private val activities: ActivityRepository,
) {
    suspend operator fun invoke(): ApiResult<IdeaBoard> =
        coroutineScope {
            val ideas = async { repository.list() }
            val names = async { members.namesOrEmpty() }
            val planned = async { activities.listOrEmpty() }
            val loadedNames = names.await()
            val next = nextActivities(planned.await())
            ideas.await().map { IdeaBoard(it, loadedNames, next) }
        }
}

class LoadIdeaUseCase(
    private val repository: IdeaRepository,
    private val members: MemberDirectory,
    private val activities: ActivityRepository,
) {
    suspend operator fun invoke(ideaId: String): ApiResult<IdeaDetail> =
        coroutineScope {
            val idea = async { repository.get(ideaId) }
            val names = async { members.namesOrEmpty() }
            val planned = async { activities.list() }
            val loadedNames = names.await()
            val dates = planned.await()
            val own = plannedFor((dates as? ApiResult.Success)?.data.orEmpty(), ideaId)
            val error = (dates as? ApiResult.Failure)?.error
            idea.await().map { IdeaDetail(it, loadedNames, own, error) }
        }
}

class SaveIdeaUseCase(
    private val repository: IdeaRepository,
    private val sync: LeisureSync,
) {
    /** Nach Erfolg sofort abgleichen, damit spätere Entscheidungen gemeldet werden (REQ-LEIS-006). */
    suspend operator fun invoke(draft: IdeaDraft): ApiResult<Idea> {
        validateIdea(draft)?.let { return ApiResult.Failure(it) }
        val trimmed =
            draft.copy(
                title = draft.title.trim(),
                emoji = draft.emoji.trim(),
                note = draft.note.trim(),
                link = draft.link.trim(),
            )
        val result = draft.ideaId?.let { repository.update(it, trimmed) } ?: repository.create(trimmed)
        if (result is ApiResult.Success) sync.requestNow()
        return result
    }
}

class DeleteIdeaUseCase(
    private val repository: IdeaRepository,
    private val sync: LeisureSync,
) {
    /** Nach Erfolg abgleichen, damit die Zahl an der Leiste stimmt. */
    suspend operator fun invoke(ideaId: String): ApiResult<Unit> =
        repository.delete(ideaId).also { if (it is ApiResult.Success) sync.requestNow() }
}

/** Nimmt die geladene [Idea], damit nur der gesehene Stand freigegeben oder abgelehnt wird (REQ-LEIS-002). */
class ReviewIdeaUseCase(
    private val repository: IdeaRepository,
    private val sync: LeisureSync,
) {
    suspend fun approve(idea: Idea): ApiResult<Idea> = repository.approve(idea.id, idea.version).synced()

    suspend fun reject(
        idea: Idea,
        reason: String,
    ): ApiResult<Idea> {
        validateRejection(reason)?.let { return ApiResult.Failure(it) }
        return repository.reject(idea.id, idea.version, reason.trim()).synced()
    }

    private fun ApiResult<Idea>.synced() = also { if (it is ApiResult.Success) sync.requestNow() }
}

class VoteIdeaUseCase(
    private val repository: IdeaRepository,
) {
    suspend fun toggle(
        idea: Idea,
        memberId: String,
    ): ApiResult<Idea> = if (idea.hasVoted(memberId)) repository.unvote(idea.id) else repository.vote(idea.id)
}
