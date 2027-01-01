package de.familyplanner.core.events

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EventNotifierTest {
    @Test
    fun `dispatchSafely delivers pending events once`() =
        runTest {
            var calls = 0

            EventNotifier { calls++ }.dispatchSafely()

            assertEquals(1, calls)
        }

    @Test
    fun `dispatchSafely swallows a failing delivery`() = runTest { EventNotifier { error("boom") }.dispatchSafely() }

    @Test
    fun `dispatchSafely passes cancellation on`() =
        runTest {
            assertFailsWith<CancellationException> {
                EventNotifier { throw CancellationException("stop") }.dispatchSafely()
            }
        }
}
