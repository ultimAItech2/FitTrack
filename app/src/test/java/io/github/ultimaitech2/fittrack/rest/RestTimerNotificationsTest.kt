package io.github.ultimaitech2.fittrack.rest

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.ultimaitech2.fittrack.RestTimerReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class RestTimerNotificationsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alarms get() = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val notifications get() = shadowOf(context.getSystemService(NotificationManager::class.java))
    private val endsAt = System.currentTimeMillis() + 90_000

    @Before fun allowNotifications() {
        notifications.setNotificationsEnabled(true)
    }

    @Test fun channelIdsStayFixed() {
        // Channel settings are fixed on a phone once created; changing these ids loses them.
        RestTimerNotifications.ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertEquals(setOf("rest_countdown", "rest_done"), manager.notificationChannels.map { it.id }.toSet())
        val done = manager.getNotificationChannel("rest_done")
        assertNull("The end of a rest vibrates only", done.sound)
        assertTrue(done.shouldVibrate())
    }

    @Test fun startShowsTheCountdownAndSetsTheAlarm() {
        RestTimerNotifications.start(context, endsAt, "Bench press")
        assertNotNull(notifications.getNotification(RestTimerNotifications.NOTIFICATION_ID))
        val alarm = alarms.nextScheduledAlarm
        assertNotNull(alarm)
        assertEquals(endsAt, alarm!!.triggerAtTime)
        val intent = shadowOf(alarm.operation).savedIntent
        assertEquals(RestTimerReceiver::class.java.name, intent.component!!.className)
        assertEquals(endsAt, intent.getLongExtra(RestTimerNotifications.EXTRA_ENDS_AT, -1))
    }

    @Test fun theAlarmEndsTheRest() {
        RestTimerNotifications.start(context, endsAt, "Bench press")
        RestTimerReceiver().onReceive(context, Intent().putExtra(RestTimerNotifications.EXTRA_ENDS_AT, endsAt))
        val shown = notifications.getNotification(RestTimerNotifications.NOTIFICATION_ID)
        assertEquals("rest_done", shown.channelId)
    }

    @Test fun anOutdatedAlarmIsIgnored() {
        RestTimerNotifications.start(context, endsAt, "Bench press")
        RestTimerReceiver().onReceive(context, Intent().putExtra(RestTimerNotifications.EXTRA_ENDS_AT, endsAt - 15_000))
        assertEquals("rest_countdown", notifications.getNotification(RestTimerNotifications.NOTIFICATION_ID).channelId)
    }

    @Test fun cancelClearsEverything() {
        RestTimerNotifications.start(context, endsAt, "Bench press")
        RestTimerNotifications.cancel(context)
        assertNull(alarms.nextScheduledAlarm)
        assertNull(notifications.getNotification(RestTimerNotifications.NOTIFICATION_ID))
        // A late alarm after a cancel does nothing.
        RestTimerReceiver().onReceive(context, Intent().putExtra(RestTimerNotifications.EXTRA_ENDS_AT, endsAt))
        assertNull(notifications.getNotification(RestTimerNotifications.NOTIFICATION_ID))
    }
}
