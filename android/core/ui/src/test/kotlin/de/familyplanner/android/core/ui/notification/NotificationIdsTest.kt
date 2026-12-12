package de.familyplanner.android.core.ui.notification

import org.junit.Test
import kotlin.test.assertEquals

class NotificationIdsTest {
    @Test
    fun `REQ-TASK-031 deadline reminder and reward notice never share a notification id window`() {
        val overlapping =
            NotificationIds.occupied.flatMapIndexed { index, first ->
                NotificationIds.occupied
                    .drop(index + 1)
                    .filter { second -> first.first <= second.last && second.first <= first.last }
                    .map { second -> first to second }
            }

        assertEquals(emptyList(), overlapping)
    }
}
