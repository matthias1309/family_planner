package de.familyplanner.android.feature.tasks.domain.board

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.feature.tasks.domain.catalog.CatalogInput
import de.familyplanner.android.feature.tasks.domain.catalog.CatalogTask
import de.familyplanner.android.feature.tasks.domain.notice.TaskNotice
import de.familyplanner.android.feature.tasks.domain.reminder.TaskReminder
import kotlinx.coroutines.flow.Flow
import java.time.Instant

// Spiegelt die elf Endpunkte für Karten und Board; Aufteilen würde nur Adapter und Fakes verdoppeln.
@Suppress("TooManyFunctions")
interface TaskRepository {
    suspend fun board(): ApiResult<List<TaskLane>>

    suspend fun history(
        memberId: String,
        limit: Int,
    ): ApiResult<List<TaskCard>>

    /** [notes]: Notiz je Katalogaufgabe, nur für IDs aus [catalogTaskIds] (REQ-TASK-029). */
    suspend fun assign(
        memberId: String,
        catalogTaskIds: List<String>,
        dueAt: Instant?,
        notes: Map<String, String>,
    ): ApiResult<List<TaskCard>>

    /** `null` entfernt die Notiz (REQ-TASK-029). */
    suspend fun setNote(
        cardId: String,
        note: String?,
    ): ApiResult<TaskCard>

    /** `null` entfernt die Frist (REQ-TASK-026). */
    suspend fun setDueDate(
        cardId: String,
        dueAt: Instant?,
    ): ApiResult<TaskCard>

    /** Kind nimmt eine freigegebene Aufgabe; [alreadyDone] meldet sie sofort (REQ-TASK-028). */
    suspend fun takeFromPool(
        catalogTaskId: String,
        alreadyDone: Boolean,
    ): ApiResult<TaskCard>

    suspend fun report(cardId: String): ApiResult<TaskCard>

    suspend fun withdraw(cardId: String): ApiResult<TaskCard>

    suspend fun accept(cardId: String): ApiResult<TaskCard>

    suspend fun reject(
        cardId: String,
        reason: String?,
    ): ApiResult<TaskCard>

    suspend fun remove(cardId: String): ApiResult<Unit>
}

interface CatalogRepository {
    suspend fun list(): ApiResult<List<CatalogTask>>

    /** Für Kinder freigegebene Aufgaben (REQ-TASK-011). */
    suspend fun pool(): ApiResult<List<CatalogTask>>

    suspend fun create(input: CatalogInput): ApiResult<CatalogTask>

    suspend fun update(
        id: String,
        input: CatalogInput,
    ): ApiResult<CatalogTask>

    suspend fun archive(id: String): ApiResult<Unit>
}

/** Lokaler Lese-Stand des Boards (ADR-0011). Fehler beim Speichern sind nie ein Nutzerfehler. */
interface BoardCache {
    /** Gespeicherter Stand für dieses Mitglied, sonst `null`. */
    suspend fun read(memberId: String): BoardSnapshot?

    suspend fun write(
        memberId: String,
        board: BoardSnapshot,
    )

    /** Ändert den Stand dieses Mitglieds atomar; ohne passenden Stand geschieht nichts. */
    suspend fun update(
        memberId: String,
        change: (BoardSnapshot) -> BoardSnapshot,
    )

    suspend fun clear()

    /** Für das Badge: letzter Stand samt Besitzer, `null` ohne Stand. */
    fun observe(): Flow<CachedBoard?>
}

interface TaskNotifier {
    fun announce(notice: TaskNotice)

    fun remind(reminder: TaskReminder)
}

/** Plant lokale Fristerinnerungen; je Karte höchstens ein Alarm, erneutes Planen ersetzt ihn (ADR-0013). */
interface TaskReminderScheduler {
    fun schedule(reminders: List<TaskReminder>)
}

/** Stößt den Abgleich im Hintergrund an (WorkManager, ADR-0013). */
interface TaskSync {
    fun requestNow()

    fun schedulePeriodic()
}
