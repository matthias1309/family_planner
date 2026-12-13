package de.familyplanner.android.feature.leisure.domain.notice

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.Session
import de.familyplanner.android.core.data.session.SessionState
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.feature.leisure.domain.IdeaNoticeStore
import de.familyplanner.android.feature.leisure.domain.IdeaNotifier
import de.familyplanner.android.feature.leisure.domain.IdeaRepository
import de.familyplanner.android.feature.leisure.domain.MemberDirectory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock

enum class IdeaSyncOutcome { SYNCED, UNREACHABLE, SIGNED_OUT }

/** Angemeldete Session, nachdem sie aus dem Speicher geladen ist (im Worker evtl. noch `Loading`). */
internal suspend fun SessionStore.awaitSession(): Session? =
    (
        state.first {
            it !is SessionState.Loading
        } as? SessionState.SignedIn
    )?.session

/** Gleicht die Ideen mit dem Server ab: Hinweise und Abgleich-Stand (REQ-LEIS-006). */
class SyncIdeaNoticesUseCase(
    private val sessions: SessionStore,
    private val repository: IdeaRepository,
    private val members: MemberDirectory,
    private val store: IdeaNoticeStore,
    private val notifier: IdeaNotifier,
    private val clock: Clock = Clock.system(BerlinZone),
) {
    // Periodischer und sofortiger Abgleich können gleichzeitig laufen; sonst gäbe es doppelte Meldungen.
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
            val isParent = session.role == Role.PARENT
            val previous = store.read(session.memberId)
            val names = if (isParent && previous != null) (members.names() as? ApiResult.Success)?.data.orEmpty() else emptyMap()
            ideaNotices(isParent, session.memberId, previous, current, names).forEach(notifier::announce)
            store.write(session.memberId, IdeaSnapshot(current.associate { it.id to it.status }, clock.instant()))
            IdeaSyncOutcome.SYNCED
        }

    private suspend fun signOut(): IdeaSyncOutcome {
        store.clear()
        return IdeaSyncOutcome.SIGNED_OUT
    }
}
