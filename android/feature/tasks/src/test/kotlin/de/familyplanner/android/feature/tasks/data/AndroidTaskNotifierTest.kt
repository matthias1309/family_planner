package de.familyplanner.android.feature.tasks.data

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.familyplanner.android.core.ui.notification.NotificationIds
import de.familyplanner.android.feature.tasks.TaskOpenRequests
import de.familyplanner.android.feature.tasks.domain.notice.TaskNotice
import de.familyplanner.android.feature.tasks.domain.reminder.TaskReminder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class AndroidTaskNotifierTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = shadowOf(app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
    private val notifier = AndroidTaskNotifier(app)

    private fun grant() = shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")

    private fun texts(): Pair<String?, String?> {
        val extras = manager.allNotifications.single().extras
        return extras.getString("android.title") to extras.getCharSequence("android.text")?.toString()
    }

    @Test
    fun `REQ-TASK-030 reported notice names the child and the task`() {
        grant()

        notifier.announce(TaskNotice.Reported("t-1", "Bad putzen", "Lea"))

        assertEquals("Lea hat „Bad putzen“ erledigt" to "Bitte abnehmen.", texts())
    }

    @Test
    fun `REQ-TASK-030 assigned notice invites the child`() {
        grant()

        notifier.announce(TaskNotice.Assigned("t-1", "Bad putzen"))

        assertEquals("Neue Aufgabe: Bad putzen" to "Erledige sie, wann es passt.", texts())
    }

    @Test
    fun `REQ-TASK-030 accepted notice shows the points`() {
        grant()

        notifier.announce(TaskNotice.Accepted("t-1", "Bad putzen", 3))
        notifier.announce(TaskNotice.Accepted("t-2", "Müll", 1))

        val texts = manager.allNotifications.map { it.extras.getCharSequence("android.text")?.toString() }.toSet()
        assertEquals(setOf("+3 Punkte", "+1 Punkt"), texts)
    }

    @Test
    fun `REQ-TASK-030 rejected notice carries the reason or a default`() {
        grant()

        notifier.announce(TaskNotice.Rejected("t-1", "Zimmer", "Unter dem Bett"))
        notifier.announce(TaskNotice.Rejected("t-2", "Bad", null))

        val texts = manager.allNotifications.map { it.extras.getCharSequence("android.text")?.toString() }.toSet()
        assertEquals(setOf("Unter dem Bett", "Bitte noch einmal ansehen."), texts)
    }

    @Test
    fun `REQ-TASK-030 notice uses its own channel, id range and opens tasks`() {
        grant()

        notifier.announce(TaskNotice.Assigned("t-1", "Bad"))

        val notification = manager.allNotifications.single()
        assertEquals(CHANNEL_TASKS, notification.channelId)
        assertEquals(
            "Aufgaben",
            (app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).getNotificationChannel(CHANNEL_TASKS).name,
        )
        assertTrue(manager.size() == 1)
        val pending = shadowOf(notification.contentIntent)
        assertEquals(true, pending.savedIntent.getBooleanExtra(TaskOpenRequests.EXTRA_OPEN_TASKS, false))
        assertTrue(manager.getNotification(NotificationIds.TASK_BASE + ("t-1".hashCode() and NotificationIds.WINDOW_MASK)) != null)
    }

    @Test
    fun `REQ-TASK-030 without the notification permission nothing is shown`() {
        notifier.announce(TaskNotice.Assigned("t-1", "Bad"))

        assertTrue(manager.allNotifications.isEmpty())
    }

    @Test
    fun `REQ-TASK-031 reminder names the task and the due time`() {
        grant()

        notifier.remind(TaskReminder("t-1", "Bad putzen", Instant.parse("2026-11-01T17:00:00Z"), Instant.parse("2026-11-01T15:00:00Z")))

        assertEquals("Frist bald: Bad putzen" to "Bis So. 01.11. 18:00 erledigen.", texts())
    }

    @Test
    fun `REQ-TASK-032 the note replaces the default text of a new task`() {
        grant()

        notifier.announce(TaskNotice.Assigned("t-1", "Bad putzen", "Heizung"))

        assertEquals("Neue Aufgabe: Bad putzen" to "Notiz: Heizung", texts())
    }

    @Test
    fun `REQ-TASK-032 a changed note has its own notice`() {
        grant()

        notifier.announce(TaskNotice.NoteChanged("t-1", "Bad putzen", "Heizung"))

        assertEquals("Neue Notiz: Bad putzen" to "Heizung", texts())
    }

    @Test
    fun `REQ-TASK-032 a rejection shows the reason and the changed note`() {
        grant()

        notifier.announce(TaskNotice.Rejected("t-1", "Bad", "Ecken fehlen", "Heizung"))

        assertEquals("Ecken fehlen\nNotiz: Heizung", texts().second)
    }

    @Test
    fun `REQ-TASK-032 the reminder adds the note as a second line`() {
        grant()
        val due = Instant.parse("2026-11-01T17:00:00Z")

        notifier.remind(TaskReminder("t-1", "Bad putzen", due, due.minusSeconds(7200), "Heizung"))

        assertEquals("Bis So. 01.11. 18:00 erledigen.\nNotiz: Heizung", texts().second)
    }
}
