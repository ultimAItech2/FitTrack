package io.github.ultimaitech2.fittrack

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.ultimaitech2.fittrack.rest.RestTimerNotifications

/**
 * Fired by the alarm at the end of a rest. Keeps the class name of the
 * earlier app version, so an alarm set by it before the update still arrives.
 */
class RestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RestTimerNotifications.finish(context, intent.getLongExtra(RestTimerNotifications.EXTRA_ENDS_AT, -1))
    }
}
