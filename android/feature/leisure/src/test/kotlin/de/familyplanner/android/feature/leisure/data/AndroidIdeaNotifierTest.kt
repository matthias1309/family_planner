package de.familyplanner.android.feature.leisure.data

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.familyplanner.android.core.ui.notification.NotificationIds
import de.familyplanner.android.feature.leisure.LeisureOpenRequests
import de.familyplanner.android.feature.leisure.domain.notice.IdeaNotice
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class AndroidIdeaNotifierTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = shadowOf(app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
    private val notifier = AndroidIdeaNotifier(app)

    private fun grant() = shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")

    private fun texts() =
        manager.allNotifications
            .map { it.extras.getString("android.title") to it.extras.getCharSequence("android.text")?.toString() }
            .toSet()

    @Test
    fun `REQ-LEIS-006 parents read who suggests what`() {
        grant()

        notifier.announce(IdeaNotice.Proposed("i-1", "Ben", "Kletterhalle", "🧗"))
        notifier.announce(IdeaNotice.Proposed("i-2", null, "Eis", "🍦"))

        assertEquals(
            setOf("Ben schlägt 🧗 Kletterhalle vor" to "Tippe zum Prüfen", "Ein Kind schlägt 🍦 Eis vor" to "Tippe zum Prüfen"),
            texts(),
        )
    }

    @Test
    fun `REQ-LEIS-006 children read the decision and the reason`() {
        grant()

        notifier.announce(IdeaNotice.Approved("i-1", "Eis", "🍦"))
        notifier.announce(IdeaNotice.Rejected("i-2", "Zoo", "🦁", "Zu weit"))
        notifier.announce(IdeaNotice.Rejected("i-3", "Kino", "🎬", null))

        assertEquals(
            setOf(
                "🍦 Eis ist freigegeben" to "Alle sehen deine Idee jetzt",
                "🦁 Zoo wurde abgelehnt" to "Zu weit",
                "🎬 Kino wurde abgelehnt" to "Ohne Begründung",
            ),
            texts(),
        )
    }

    @Test
    fun `REQ-LEIS-006 notice uses its own channel and id range and opens leisure`() {
        grant()

        notifier.announce(IdeaNotice.Approved("i-1", "Eis", "🍦"))

        val notification = manager.getNotification(NotificationIds.LEISURE_BASE + ("i-1".hashCode() and NotificationIds.WINDOW_MASK))
        assertEquals(CHANNEL_LEISURE, notification.channelId)
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertTrue(intent.getBooleanExtra(LeisureOpenRequests.EXTRA_OPEN_LEISURE, false))
    }

    @Test
    fun `REQ-LEIS-006 without the notification permission nothing is shown`() {
        notifier.announce(IdeaNotice.Approved("i-1", "Eis", "🍦"))

        assertTrue(manager.allNotifications.isEmpty())
    }
}
