package io.github.ultimaitech2.fittrack;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * The rest timer outside the app: an ongoing notification whose countdown is
 * drawn by Android itself (so it keeps running on the lock screen while the
 * app sleeps), and an alarm that turns it into a vibrating "Rest over"
 * notification at the end time.
 */
final class RestTimerNotifications {

    static final String CHANNEL_COUNTDOWN = "rest_countdown";
    static final String CHANNEL_DONE = "rest_done";
    static final int NOTIFICATION_ID = 4711;
    static final String EXTRA_ENDS_AT = "endsAt";
    static final String EXTRA_TITLE = "title";

    private static final String PREFS = "rest_timer";
    private static final long[] VIBRATION = { 0, 350, 150, 350 };
    /** "Rest over" disappears by itself after this long. */
    private static final long DONE_TIMEOUT_MS = 10 * 60 * 1000;

    private RestTimerNotifications() {}

    static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;

        // Default importance so it appears on the lock screen, but silent.
        NotificationChannel countdown = new NotificationChannel(
            CHANNEL_COUNTDOWN,
            "Rest timer",
            NotificationManager.IMPORTANCE_DEFAULT
        );
        countdown.setDescription("Countdown between sets, also on the lock screen.");
        countdown.setSound(null, null);
        countdown.enableVibration(false);
        countdown.setShowBadge(false);
        countdown.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(countdown);

        // Vibrate only, no sound, as chosen by the owner.
        NotificationChannel done = new NotificationChannel(CHANNEL_DONE, "Rest over", NotificationManager.IMPORTANCE_HIGH);
        done.setDescription("Vibrates when the rest between sets is over.");
        done.setSound(null, null);
        done.enableVibration(true);
        done.setVibrationPattern(VIBRATION);
        done.setShowBadge(false);
        done.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(done);
    }

    static void start(Context context, long endsAt, String title) {
        prefs(context).edit().putLong(EXTRA_ENDS_AT, endsAt).putString(EXTRA_TITLE, title).apply();
        ensureChannels(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null && notificationsAllowed(context)) {
            manager.notify(NOTIFICATION_ID, buildCountdown(context, endsAt, title));
        }
        scheduleAlarm(context, endsAt, title);
    }

    static void cancel(Context context) {
        prefs(context).edit().clear().apply();
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        if (alarms != null) alarms.cancel(alarmIntent(context, 0, ""));
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) manager.cancel(NOTIFICATION_ID);
    }

    /** Called by the alarm. Ignores alarms for a timer that was changed or skipped since. */
    static void finish(Context context, long endsAt) {
        SharedPreferences prefs = prefs(context);
        if (prefs.getLong(EXTRA_ENDS_AT, -1) != endsAt) return;
        String title = prefs.getString(EXTRA_TITLE, "");
        prefs.edit().clear().apply();
        ensureChannels(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null && notificationsAllowed(context)) {
            manager.notify(NOTIFICATION_ID, buildDone(context, title));
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) vibrate(context);
        } else {
            // Without notifications there is nothing to carry the vibration, so vibrate directly.
            vibrate(context);
        }
    }

    static boolean notificationsAllowed(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        return manager != null && (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || manager.areNotificationsEnabled());
    }

    static boolean canScheduleExact(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        return alarms != null && alarms.canScheduleExactAlarms();
    }

    private static Notification buildCountdown(Context context, long endsAt, String title) {
        Notification.Builder builder = builder(context, CHANNEL_COUNTDOWN)
            .setContentTitle(title.isEmpty() ? "Rest" : "Rest · " + title)
            .setContentText("Next set when the timer ends")
            .setWhen(endsAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STOPWATCH);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) builder.setChronometerCountDown(true);
        // Android 16: ask to show as a Live Update (status bar chip, top of the lock screen).
        // This is Notification.EXTRA_REQUEST_PROMOTED_ONGOING. The constant and
        // Builder.setRequestPromotedOngoing() only exist from SDK 36.1; the project
        // compiles against 36, so the extra is set by its value. Older Android ignores it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.getExtras().putBoolean("android.requestPromotedOngoing", true);
        }
        return builder.build();
    }

    private static Notification buildDone(Context context, String title) {
        Notification.Builder builder = builder(context, CHANNEL_DONE)
            .setContentTitle("Rest over")
            .setContentText(title.isEmpty() ? "Time for the next set" : "Time for the next set · " + title)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_ALARM);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setTimeoutAfter(DONE_TIMEOUT_MS);
        } else {
            builder.setPriority(Notification.PRIORITY_HIGH).setVibrate(VIBRATION);
        }
        return builder.build();
    }

    private static Notification.Builder builder(Context context, String channel) {
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(context, channel)
            : new Notification.Builder(context);
        return builder
            .setSmallIcon(R.drawable.ic_stat_rest)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openApp(context));
    }

    private static PendingIntent openApp(Context context) {
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (launch == null) launch = new Intent(context, MainActivity.class);
        launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent alarmIntent(Context context, long endsAt, String title) {
        Intent intent = new Intent(context, RestTimerReceiver.class)
            .putExtra(EXTRA_ENDS_AT, endsAt)
            .putExtra(EXTRA_TITLE, title);
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void scheduleAlarm(Context context, long endsAt, String title) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        if (alarms == null) return;
        PendingIntent pending = alarmIntent(context, endsAt, title);
        if (canScheduleExact(context)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending);
            } else {
                alarms.setExact(AlarmManager.RTC_WAKEUP, endsAt, pending);
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Without "Alarms & reminders" Android may deliver this a little late.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending);
        } else {
            alarms.set(AlarmManager.RTC_WAKEUP, endsAt, pending);
        }
    }

    private static void vibrate(Context context) {
        Vibrator vibrator = context.getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createWaveform(VIBRATION, -1),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            );
        } else {
            vibrator.vibrate(VIBRATION, -1);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
