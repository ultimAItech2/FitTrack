package io.github.ultimaitech2.fittrack;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fired by the alarm at the end of a rest. */
public class RestTimerReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        RestTimerNotifications.finish(context, intent.getLongExtra(RestTimerNotifications.EXTRA_ENDS_AT, -1));
    }
}
