package de.familyplanner.android.feature.leisure.domain.activity.notice

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.map
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNoticeStore
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNotifier
import de.familyplanner.android.feature.leisure.domain.activity.ActivityRepository
import de.familyplanner.android.feature.leisure.domain.activity.ActivityStatus
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRepository
import de.familyplanner.android.feature.leisure.domain.diary.recordsVanished
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSyncOutcome
import de.familyplanner.android.feature.leisure.domain.notice.awaitSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate

private fun Activity.known(memberId: String) = KnownActivity(ideaTitle, ideaEmoji, schedule, memberId in participantIds, isCompleted)

/** Gleicht die Termine mit dem Server ab: Hinweise und Abgleich-Stand (REQ-LEIS-011). */
class SyncActivityNoticesUseCase(
    private val sessions: SessionStore,
    private val repository: ActivityRepository,
    private val store: ActivityNoticeStore,
    private val notifier: ActivityNotifier,
    private val diary: DiaryRepository,
    private val clock: Clock = Clock.system(BerlinZone),
) {
    // Schützt vor doppelten Meldungen und davor, dass ein Abgleich eine eigene Änderung überschreibt.
    private val mutex = Mutex()

    suspend operator fun invoke(): IdeaSyncOutcome =
        mutex.withLock {
            val session = sessions.awaitSession() ?: return@withLock signOut()
            val current =
                when (val result = repository.list()) {
                    is ApiResult.Success -> result.data
                    is ApiResult.Failure -> return@withLock failed(result.error)
                }
            val previous = store.read(session.memberId)
            val today = LocalDate.now(clock)
            val completed =
                when (val result = completedElsewhere(vanishedActivities(previous, current, today))) {
                    is ApiResult.Success -> result.data
                    // Ohne neuen Stand versucht es der nächste Lauf erneut.
                    is ApiResult.Failure -> return@withLock failed(result.error)
                }
            activityNotices(session.memberId, previous, current, today, completed).forEach(notifier::announce)
            val planned = current.filter { it.status == ActivityStatus.PLANNED }
            store.write(session.memberId, ActivitySnapshot(planned.associate { it.id to it.known(session.memberId) }))
            IdeaSyncOutcome.SYNCED
        }

    // Das Tagebuch wird nur gelesen, wenn ein Termin verschwunden ist (REQ-LEIS-020).
    private suspend fun completedElsewhere(candidates: Map<String, KnownActivity>): ApiResult<Set<String>> {
        if (candidates.isEmpty()) return ApiResult.Success(emptySet())
        return diary.list().map { entries -> candidates.filterValues { known -> entries.any { it.recordsVanished(known) } }.keys }
    }

    /** Auf diesem Gerät erledigt: Verschwindet der Termin später, ist er nicht abgesagt. */
    suspend fun recordCompleted(activityId: String) =
        mutex.withLock {
            val memberId = sessions.current?.memberId ?: return@withLock
            val snapshot = store.read(memberId) ?: return@withLock
            val known = snapshot.activities[activityId] ?: return@withLock
            store.write(memberId, ActivitySnapshot(snapshot.activities + (activityId to known.copy(isCompleted = true))))
        }

    /** Eigene Änderungen sofort merken, damit dieses Gerät sie nicht meldet. Ohne Stand bleibt die Basislinie offen. */
    suspend fun recordOwn(activity: Activity) =
        mutex.withLock {
            val memberId = sessions.current?.memberId ?: return@withLock
            val snapshot = store.read(memberId) ?: return@withLock
            val others = snapshot.activities - activity.id
            val updated =
                if (activity.status == ActivityStatus.PLANNED) others + (activity.id to activity.known(memberId)) else others
            store.write(memberId, ActivitySnapshot(updated))
        }

    private suspend fun failed(error: AppError): IdeaSyncOutcome =
        if (error == AppError.Unauthorized) signOut() else IdeaSyncOutcome.UNREACHABLE

    private suspend fun signOut(): IdeaSyncOutcome {
        store.clear()
        return IdeaSyncOutcome.SIGNED_OUT
    }
}
