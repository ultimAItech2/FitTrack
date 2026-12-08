package io.github.ultimaitech2.fittrack.rest

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import io.github.ultimaitech2.fittrack.MainActivity
import io.github.ultimaitech2.fittrack.R
import io.github.ultimaitech2.fittrack.RestTimerReceiver

/**
 * The rest timer outside the app: an ongoing notification whose countdown is
 * drawn by Android itself (so it keeps running on the lock screen while the
 * app sleeps), and an alarm that turns it into a vibrating "Rest over"
 * notification at the end time.
 *
 * Channel ids and settings must stay as they are: Android fixes a channel's
 * sound and vibration once it has been created on a phone.
 */
object RestTimerNotifications {
    const val CHANNEL_COUNTDOWN = "rest_countdown"
    const val CHANNEL_DONE = "rest_done"
    const val NOTIFICATION_ID = 4711
    const val EXTRA_ENDS_AT = "endsAt"
    const val EXTRA_TITLE = "title"

    private const val PREFS = "rest_timer"
    private val VIBRATION = longArrayOf(0, 350, 150, 350)
    /** "Rest over" disappears by itself after this long. */
    private const val DONE_TIMEOUT_MS = 10 * 60 * 1000L

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        // Default importance so it appears on the lock screen, but silent.
        val countdown = NotificationChannel(CHANNEL_COUNTDOWN, "Rest timer", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Countdown between sets, also on the lock screen."
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(countdown)

        // Vibrate only, no sound, as chosen by the owner.
        val done = NotificationChannel(CHANNEL_DONE, "Rest over", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Vibrates when the rest between sets is over."
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = VIBRATION
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(done)
    }

    fun start(context: Context, endsAt: Long, title: String) {
        prefs(context).edit().putLong(EXTRA_ENDS_AT, endsAt).putString(EXTRA_TITLE, title).apply()
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager != null && notificationsAllowed(context)) {
            manager.notify(NOTIFICATION_ID, buildCountdown(context, endsAt, title))
        }
        scheduleAlarm(context, endsAt, title)
    }

    fun cancel(context: Context) {
        prefs(context).edit().clear().apply()
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context, 0, ""))
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    /** Called by the alarm. Ignores alarms for a timer that was changed or stopped since. */
    fun finish(context: Context, endsAt: Long) {
        val prefs = prefs(context)
        if (prefs.getLong(EXTRA_ENDS_AT, -1) != endsAt) return
        val title = prefs.getString(EXTRA_TITLE, "") ?: ""
        prefs.edit().clear().apply()
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager != null && notificationsAllowed(context)) {
            manager.notify(NOTIFICATION_ID, buildDone(context, title))
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) vibrate(context)
        } else {
            // Without notifications there is nothing to carry the vibration, so vibrate directly.
            vibrate(context)
        }
    }

    fun notificationsAllowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.N || manager.areNotificationsEnabled()
    }

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    }

    /** Android 16+: whether the countdown may show as a Live Update. Null on older Android. */
    fun liveUpdatesAllowed(context: Context): Boolean? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return null
        return context.getSystemService(NotificationManager::class.java)?.canPostPromotedNotifications() == true
    }

    private fun buildCountdown(context: Context, endsAt: Long, title: String): Notification {
        val builder = builder(context, CHANNEL_COUNTDOWN)
            .setContentTitle(if (title.isEmpty()) "Rest" else "Rest · $title")
            .setContentText("Next set when the timer ends")
            .setWhen(endsAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STOPWATCH)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) builder.setChronometerCountDown(true)
        // Android 16: ask to show as a Live Update (status bar chip, top of the lock screen).
        // This is Notification.EXTRA_REQUEST_PROMOTED_ONGOING, set by its value so older
        // Android simply ignores it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.extras.putBoolean("android.requestPromotedOngoing", true)
        }
        return builder.build()
    }

    private fun buildDone(context: Context, title: String): Notification {
        val builder = builder(context, CHANNEL_DONE)
            .setContentTitle("Rest over")
            .setContentText(if (title.isEmpty()) "Time for the next set" else "Time for the next set · $title")
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_ALARM)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setTimeoutAfter(DONE_TIMEOUT_MS)
        } else {
            @Suppress("DEPRECATION")
            builder.setPriority(Notification.PRIORITY_HIGH).setVibrate(VIBRATION)
        }
        return builder.build()
    }

    private fun builder(context: Context, channel: String): Notification.Builder {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, channel)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
        return builder
            .setSmallIcon(R.drawable.ic_stat_rest)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openApp(context))
    }

    private fun openApp(context: Context): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent(context, MainActivity::class.java)
        launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun alarmIntent(context: Context, endsAt: Long, title: String): PendingIntent {
        val intent = Intent(context, RestTimerReceiver::class.java)
            .putExtra(EXTRA_ENDS_AT, endsAt)
            .putExtra(EXTRA_TITLE, title)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun scheduleAlarm(context: Context, endsAt: Long, title: String) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = alarmIntent(context, endsAt, title)
        if (canScheduleExact(context)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending)
            } else {
                alarms.setExact(AlarmManager.RTC_WAKEUP, endsAt, pending)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Without "Alarms & reminders" Android may deliver this a little late.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending)
        } else {
            alarms.set(AlarmManager.RTC_WAKEUP, endsAt, pending)
        }
    }

    private fun vibrate(context: Context) {
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            vibrator.vibrate(
                VibrationEffect.createWaveform(VIBRATION, -1),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(VIBRATION, -1)
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
