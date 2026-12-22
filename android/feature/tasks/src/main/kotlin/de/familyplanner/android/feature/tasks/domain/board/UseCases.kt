package de.familyplanner.android.feature.tasks.domain.board

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.data.validationFailure
import de.familyplanner.android.core.ui.BerlinZone
import java.time.Clock
import java.time.Instant

/** Verbindungsprobleme, bei denen der gespeicherte Stand gezeigt wird (ADR-0011). */
private fun AppError.allowsCachedBoard() = this == AppError.Network || this == AppError.Certificate || this == AppError.Server

class LoadBoardUseCase(
    private val repository: TaskRepository,
    private val cache: BoardCache,
    private val sessions: SessionStore,
    private val clock: Clock = Clock.system(BerlinZone),
) {
    /** Gespeicherter Stand, um ihn vor der Server-Antwort zu zeigen (ADR-0018); ohne Session `null`. */
    suspend fun stored(): BoardSnapshot? {
        val memberId = sessions.current?.memberId ?: return null
        return cache.read(memberId)
    }

    suspend operator fun invoke(): BoardLoad {
        val memberId = sessions.current?.memberId ?: return BoardLoad.Failed(AppError.Unauthorized)
        return when (val result = repository.board()) {
            is ApiResult.Success -> {
                val board = BoardSnapshot(result.data, clock.instant())
                cache.write(memberId, board)
                BoardLoad.Fresh(board)
            }
            is ApiResult.Failure -> {
                val cached = if (result.error.allowsCachedBoard()) cache.read(memberId) else null
                if (cached != null) BoardLoad.Cached(cached, result.error) else BoardLoad.Failed(result.error)
            }
        }
    }
}

/** Übergang einer Karte; der lokale Stand wird sofort mitgeführt, damit Badge und Hinweis-Basislinie stimmen. */
class MoveCardUseCase(
    private val repository: TaskRepository,
    private val cache: BoardCache,
    private val sessions: SessionStore,
) {
    suspend operator fun invoke(
        cardId: String,
        action: CardAction,
        reason: String? = null,
    ): ApiResult<TaskCard> {
        val trimmed = reason?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmed != null && trimmed.length > TaskLimits.REASON_MAX) {
            return validationFailure("Begründung darf höchstens ${TaskLimits.REASON_MAX} Zeichen lang sein")
        }
        val result =
            when (action) {
                CardAction.REPORT -> repository.report(cardId)
                CardAction.WITHDRAW -> repository.withdraw(cardId)
                CardAction.ACCEPT, CardAction.ACCEPT_DIRECTLY -> repository.accept(cardId)
                CardAction.REJECT -> repository.reject(cardId, trimmed)
                CardAction.REMOVE, CardAction.PUT_BACK, CardAction.SET_DUE_DATE, CardAction.SET_NOTE ->
                    throw IllegalArgumentException("$action läuft nicht über MoveCardUseCase")
            }
        if (result is ApiResult.Success) updateCache(sessions, cache) { it.replacing(result.data) }
        return result
    }
}

class RemoveCardUseCase(
    private val repository: TaskRepository,
    private val cache: BoardCache,
    private val sessions: SessionStore,
) {
    suspend operator fun invoke(cardId: String): ApiResult<Unit> =
        repository.remove(cardId).also { result ->
            if (result is ApiResult.Success) updateCache(sessions, cache) { it.removing(cardId) }
        }
}

internal suspend fun updateCache(
    sessions: SessionStore,
    cache: BoardCache,
    change: (List<TaskLane>) -> List<TaskLane>,
) {
    val memberId = sessions.current?.memberId ?: return
    cache.update(memberId) { it.copy(lanes = change(it.lanes)) }
}

/** Setzt, ändert oder entfernt (`null`) die Frist einer Karte (REQ-TASK-026). */
class SetDueDateUseCase(
    private val repository: TaskRepository,
    private val cache: BoardCache,
    private val sessions: SessionStore,
    private val clock: Clock = Clock.system(BerlinZone),
) {
    suspend operator fun invoke(
        cardId: String,
        dueAt: Instant?,
    ): ApiResult<TaskCard> {
        validateDueAt(dueAt, clock.instant())?.let { return ApiResult.Failure(it) }
        return repository.setDueDate(cardId, dueAt).also { result ->
            if (result is ApiResult.Success) updateCache(sessions, cache) { it.replacing(result.data) }
        }
    }
}

class AssignTasksUseCase(
    private val repository: TaskRepository,
    private val clock: Clock = Clock.system(BerlinZone),
) {
    suspend operator fun invoke(
        memberId: String?,
        catalogTaskIds: List<String>,
        dueAt: Instant? = null,
        notes: Map<String, String> = emptyMap(),
    ): ApiResult<List<TaskCard>> {
        val sent = notesFor(catalogTaskIds, notes)
        return when {
            memberId == null -> validationFailure("Bitte ein Kind wählen")
            catalogTaskIds.isEmpty() -> validationFailure("Bitte mindestens eine Aufgabe wählen")
            catalogTaskIds.size > TaskLimits.ASSIGN_MAX -> validationFailure("Höchstens ${TaskLimits.ASSIGN_MAX} Aufgaben auf einmal")
            else ->
                (validateDueAt(dueAt, clock.instant()) ?: sent.values.firstNotNullOfOrNull(::validateNote))
                    ?.let { ApiResult.Failure(it) }
                    ?: repository.assign(memberId, catalogTaskIds, dueAt, sent)
        }
    }
}

/** Setzt, ändert oder entfernt (leer oder `null`) die Notiz einer Karte (REQ-TASK-029). */
class SetNoteUseCase(
    private val repository: TaskRepository,
    private val cache: BoardCache,
    private val sessions: SessionStore,
) {
    suspend operator fun invoke(
        cardId: String,
        note: String?,
    ): ApiResult<TaskCard> {
        val normalized = normalizedNote(note)
        validateNote(normalized)?.let { return ApiResult.Failure(it) }
        return repository.setNote(cardId, normalized).also { result ->
            if (result is ApiResult.Success) updateCache(sessions, cache) { it.replacing(result.data) }
        }
    }
}

class LoadHistoryUseCase(
    private val repository: TaskRepository,
) {
    suspend operator fun invoke(memberId: String): ApiResult<List<TaskCard>> = repository.history(memberId, TaskLimits.HISTORY_LIMIT)
}
