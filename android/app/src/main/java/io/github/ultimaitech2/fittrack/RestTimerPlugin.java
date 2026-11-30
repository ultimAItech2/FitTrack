package io.github.ultimaitech2.fittrack;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/** Lets the web app show its rest timer on the lock screen. See RestTimerNotifications. */
@CapacitorPlugin(
    name = "RestTimer",
    permissions = { @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS }) }
)
public class RestTimerPlugin extends Plugin {

    @Override
    public void load() {
        RestTimerNotifications.ensureChannels(getContext());
    }

    @PluginMethod
    public void start(PluginCall call) {
        Double endsAt = call.getDouble("endsAt");
        if (endsAt == null) {
            call.reject("endsAt is required");
            return;
        }
        RestTimerNotifications.start(getContext(), endsAt.longValue(), call.getString("title", ""));
        call.resolve();
    }

    @PluginMethod
    public void cancel(PluginCall call) {
        RestTimerNotifications.cancel(getContext());
        call.resolve();
    }

    @PluginMethod
    public void status(PluginCall call) {
        call.resolve(statusObject());
    }

    /** Shows Android's notification prompt where it still can; otherwise reports the current state. */
    @PluginMethod
    public void requestNotifications(PluginCall call) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && getPermissionState("notifications") != PermissionState.GRANTED) {
            requestPermissionForAlias("notifications", call, "notificationsCallback");
            return;
        }
        call.resolve(statusObject());
    }

    @PermissionCallback
    private void notificationsCallback(PluginCall call) {
        call.resolve(statusObject());
    }

    @PluginMethod
    public void openNotificationSettings(PluginCall call) {
        Intent intent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getContext().getPackageName());
        } else {
            intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName()));
        }
        launch(call, intent);
    }

    @PluginMethod
    public void openExactAlarmSettings(PluginCall call) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            call.resolve(statusObject());
            return;
        }
        launch(call, new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getContext().getPackageName())));
    }

    private void launch(PluginCall call, Intent intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            call.resolve(statusObject());
        } catch (Exception e) {
            call.reject("Could not open the settings", e);
        }
    }

    private JSObject statusObject() {
        JSObject result = new JSObject();
        String notifications;
        if (RestTimerNotifications.notificationsAllowed(getContext())) {
            notifications = "granted";
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && getPermissionState("notifications") == PermissionState.PROMPT) {
            notifications = "prompt";
        } else {
            notifications = "denied";
        }
        result.put("notifications", notifications);
        result.put("exactAlarms", RestTimerNotifications.canScheduleExact(getContext()));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            NotificationManager manager = getContext().getSystemService(NotificationManager.class);
            result.put("liveUpdates", manager != null && manager.canPostPromotedNotifications());
        }
        return result;
    }
}
