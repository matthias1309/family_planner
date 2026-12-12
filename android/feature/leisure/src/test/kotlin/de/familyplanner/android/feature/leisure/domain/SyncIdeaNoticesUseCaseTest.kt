package de.familyplanner.android.feature.leisure.domain

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.feature.leisure.domain.notice.IdeaNotice
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSyncOutcome
import de.familyplanner.android.feature.leisure.domain.notice.SyncIdeaNoticesUseCase
import de.familyplanner.android.feature.leisure.fakes.FakeIdeaNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeIdeaRepository
import de.familyplanner.android.feature.leisure.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.leisure.fakes.InMemoryIdeaNoticeStore
import de.familyplanner.android.feature.leisure.fakes.idea
import de.familyplanner.android.feature.leisure.fakes.noon
import de.familyplanner.android.feature.leisure.fakes.parentSession
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Clock
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SyncIdeaNoticesUseCaseTest {
    private val sessions = InMemorySessionStore(parentSession)
    private val repository = FakeIdeaRepository(listOf(idea("i-1", status = IdeaStatus.PENDING)))
    private val store = InMemoryIdeaNoticeStore()
    private val notifier = FakeIdeaNotifier()
    private val sync =
        SyncIdeaNoticesUseCase(sessions, repository, FakeMemberDirectory(), store, notifier, Clock.fixed(noon, ZoneOffset.UTC))
    private val earlier = "p-1" to IdeaSnapshot(emptyMap(), noon.minusSeconds(60))

    @Test
    fun `REQ-LEIS-006 first sync stores the state silently, the next one reports`() =
        runTest {
            assertEquals(IdeaSyncOutcome.SYNCED, sync())
            assertEquals(emptyList(), notifier.notices)
            assertEquals("p-1" to IdeaSnapshot(mapOf("i-1" to IdeaStatus.PENDING), noon), store.state.value)

            repository.ideas += idea("i-2", status = IdeaStatus.PENDING, authorId = "c-2")
            sync()

            assertEquals(listOf<IdeaNotice>(IdeaNotice.Proposed("i-2", "Lea", "Kletterhalle", "🧗")), notifier.notices)
        }

    @Test
    fun `REQ-LEIS-006 unreachable server keeps the state`() =
        runTest {
            store.state.value = earlier
            repository.listFailure = AppError.Network

            assertEquals(IdeaSyncOutcome.UNREACHABLE, sync())
            assertEquals(earlier, store.state.value)
            assertEquals(emptyList(), notifier.notices)
        }

    @Test
    fun `REQ-LEIS-006 revoked or signed out devices forget the state`() =
        runTest {
            store.state.value = earlier
            repository.listFailure = AppError.Unauthorized
            assertEquals(IdeaSyncOutcome.SIGNED_OUT, sync())
            assertNull(store.state.value)

            store.state.value = earlier
            sessions.setCurrent(null)
            assertEquals(IdeaSyncOutcome.SIGNED_OUT, sync())
            assertNull(store.state.value)
        }
}
