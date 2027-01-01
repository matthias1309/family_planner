package de.familyplanner.android.feature.tasks.data

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.apiCall
import de.familyplanner.android.core.data.apiCallNoContent
import de.familyplanner.android.core.data.mapAllOrNull
import de.familyplanner.android.feature.tasks.domain.board.TaskCard
import de.familyplanner.android.feature.tasks.domain.board.TaskLane
import de.familyplanner.android.feature.tasks.domain.board.TaskRepository
import de.familyplanner.api.client.TasksApi
import de.familyplanner.api.model.AssignTasksRequest
import de.familyplanner.api.model.RejectTaskRequest
import de.familyplanner.api.model.TakePoolTaskRequest
import de.familyplanner.api.model.TaskNote
import kotlinx.serialization.json.Json
import java.time.Instant

class RemoteTaskRepository(
    private val tasks: TasksApi,
    private val dueDates: TaskDueDateApi,
    private val noteApi: TaskNoteApi,
    private val json: Json,
) : TaskRepository {
    override suspend fun board(): ApiResult<List<TaskLane>> =
        apiCall(json, { tasks.getTaskBoard() }) { response -> response.data?.lanes?.mapAllOrNull { it.toDomain() } }

    override suspend fun history(
        memberId: String,
        limit: Int,
    ): ApiResult<List<TaskCard>> = apiCall(json, { tasks.getTaskHistory(memberId, limit) }) { response -> response.data?.cards() }

    override suspend fun assign(
        memberId: String,
        catalogTaskIds: List<String>,
        dueAt: Instant?,
        notes: Map<String, String>,
    ): ApiResult<List<TaskCard>> {
        val request =
            AssignTasksRequest(
                memberId = memberId,
                catalogTaskIds = catalogTaskIds,
                dueAt = dueAt?.toString(),
                // Ohne Notizen fehlt der Schlüssel, die Anfrage sieht dann aus wie bisher.
                notes = notes.map { (id, note) -> TaskNote(catalogTaskId = id, note = note) }.takeIf { it.isNotEmpty() },
            )
        return apiCall(json, { tasks.assignTasks(request) }) { response -> response.data?.cards() }
    }

    /** Der Server verlangt den Schlüssel `note`; `null` heißt „Notiz entfernen“. */
    override suspend fun setNote(
        cardId: String,
        note: String?,
    ): ApiResult<TaskCard> = apiCall(json, { noteApi.setTaskNote(cardId, noteBody(note)) }) { it.data?.toDomain() }

    /** Der Server verlangt den Schlüssel `dueAt`; `null` heißt „Frist entfernen“. */
    override suspend fun setDueDate(
        cardId: String,
        dueAt: Instant?,
    ): ApiResult<TaskCard> = apiCall(json, { dueDates.setTaskDueDate(cardId, dueDateBody(dueAt)) }) { it.data?.toDomain() }

    override suspend fun takeFromPool(
        catalogTaskId: String,
        alreadyDone: Boolean,
    ): ApiResult<TaskCard> = apiCall(json, { tasks.takePoolTask(catalogTaskId, TakePoolTaskRequest(alreadyDone)) }) { it.data?.toDomain() }

    override suspend fun report(cardId: String): ApiResult<TaskCard> = apiCall(json, { tasks.reportTask(cardId) }) { it.data?.toDomain() }

    override suspend fun withdraw(cardId: String): ApiResult<TaskCard> =
        apiCall(json, { tasks.withdrawTaskReport(cardId) }) { it.data?.toDomain() }

    override suspend fun accept(cardId: String): ApiResult<TaskCard> = apiCall(json, { tasks.acceptTask(cardId) }) { it.data?.toDomain() }

    /** Immer mit Body senden: Retrofit lehnt einen `null`-Body ab; `{}` heißt „kein Grund“. */
    override suspend fun reject(
        cardId: String,
        reason: String?,
    ): ApiResult<TaskCard> = apiCall(json, { tasks.rejectTask(cardId, RejectTaskRequest(reason)) }) { it.data?.toDomain() }

    override suspend fun remove(cardId: String): ApiResult<Unit> = apiCallNoContent(json) { tasks.removeTaskCard(cardId) }

    private fun List<de.familyplanner.api.model.TaskCard>.cards(): List<TaskCard>? = mapAllOrNull { it.toDomain() }
}
