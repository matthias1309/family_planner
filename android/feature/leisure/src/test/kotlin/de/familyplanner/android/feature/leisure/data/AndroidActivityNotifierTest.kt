package de.familyplanner.android.feature.leisure.data

import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import de.familyplanner.android.core.ui.notification.NotificationIds
import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivityNotice
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivityNoticeKind
import de.familyplanner.android.feature.leisure.fakes.nextWeek
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class AndroidActivityNotifierTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = shadowOf(context.getSystemService(NotificationManager::class.java))

    @Test
    fun `REQ-LEIS-011 every kind has its own title and the date as text`() {
        ActivityNoticeKind.entries.forEach {
            AndroidActivityNotifier(context).announce(
                ActivityNotice("x-${it.name}", it, "Kletterhalle", "🧗", Schedule(nextWeek, null, null, null)),
            )
        }

        val shown = manager.allNotifications
        val titles = shown.map { it.extras.getString("android.title") }
        assertEquals(
            setOf(
                "Eingeplant: 🧗 Kletterhalle",
                "Verschoben: 🧗 Kletterhalle",
                "Abgesagt: 🧗 Kletterhalle",
                "Du bist nicht mehr dabei: 🧗 Kletterhalle",
            ),
            titles.toSet(),
        )
        assertEquals(
            "Sa. 19.12.",
            shown
                .first()
                .extras
                .getCharSequence("android.text")
                .toString(),
        )
        val id = NotificationIds.LEISURE_ACTIVITY_BASE + ("x-PLANNED".hashCode() and NotificationIds.WINDOW_MASK)
        assertTrue(manager.getNotification(id) != null)
    }
}
