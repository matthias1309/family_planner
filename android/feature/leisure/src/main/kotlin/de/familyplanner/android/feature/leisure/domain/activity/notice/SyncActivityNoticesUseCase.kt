package de.familyplanner.android.feature.leisure.domain.activity.notice

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNoticeStore
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNotifier
import de.familyplanner.android.feature.leisure.domain.activity.ActivityRepository
import de.familyplanner.android.feature.leisure.domain.activity.ActivityStatus
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSyncOutcome
import de.familyplanner.android.feature.leisure.domain.notice.awaitSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate

private fun Activity.known(memberId: String) = KnownActivity(ideaTitle, ideaEmoji, schedule, memberId in participantIds)

/** Gleicht die Termine mit dem Server ab: Hinweise und Abgleich-Stand (REQ-LEIS-011). */
class SyncActivityNoticesUseCase(
    private val sessions: SessionStore,
    private val repository: ActivityRepository,
    private val store: ActivityNoticeStore,
    private val notifier: ActivityNotifier,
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
                    is ApiResult.Failure ->
                        return@withLock if (result.error == AppError.Unauthorized) signOut() else IdeaSyncOutcome.UNREACHABLE
                }
            val previous = store.read(session.memberId)
            activityNotices(session.memberId, previous, current, LocalDate.now(clock)).forEach(notifier::announce)
            val planned = current.filter { it.status == ActivityStatus.PLANNED }
            store.write(session.memberId, ActivitySnapshot(planned.associate { it.id to it.known(session.memberId) }))
            IdeaSyncOutcome.SYNCED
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

    private suspend fun signOut(): IdeaSyncOutcome {
        store.clear()
        return IdeaSyncOutcome.SIGNED_OUT
    }
}
