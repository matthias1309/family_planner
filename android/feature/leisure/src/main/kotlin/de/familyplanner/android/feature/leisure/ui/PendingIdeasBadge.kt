package de.familyplanner.android.feature.leisure.ui

import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionState
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.leisure.domain.IdeaNoticeStore
import de.familyplanner.android.feature.leisure.domain.pendingCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Zahl wartender Ideen aus dem lokalen Abgleich-Stand; nur für Eltern. */
class PendingIdeasBadge(
    store: IdeaNoticeStore,
    sessions: SessionStore,
) {
    val count: Flow<Int> =
        combine(sessions.state, store.observe()) { state, stored ->
            val session = (state as? SessionState.SignedIn)?.session
            val isOwnParentState = session?.role == Role.PARENT && stored?.first == session.memberId
            if (isOwnParentState) pendingCount(stored?.second?.statuses.orEmpty()) else 0
        }
}
