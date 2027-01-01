package de.familyplanner.android.core.data.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AwaitSessionTest {
    private val session = Session("token", "m", "Lea", Role.CHILD, "d")

    private fun storeEmitting(vararg states: SessionState) =
        object : SessionStore {
            override val state: Flow<SessionState> = flowOf(*states)
            override val current: Session? = null

            override suspend fun save(session: Session) = Unit

            override suspend fun clear() = Unit
        }

    @Test
    fun `awaitSession waits until the session is loaded`() =
        runTest {
            assertEquals(session, storeEmitting(SessionState.Loading, SessionState.SignedIn(session)).awaitSession())
        }

    @Test
    fun `awaitSession is null when signed out`() =
        runTest {
            assertNull(storeEmitting(SessionState.Loading, SessionState.SignedOut).awaitSession())
        }
}
