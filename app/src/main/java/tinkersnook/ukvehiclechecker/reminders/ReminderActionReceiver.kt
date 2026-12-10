package tinkersnook.ukvehiclechecker.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

/** Done and swipe-away both count as answered: pending repeats for that reminder are cancelled. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(Notifications.EXTRA_ANSWER_KEY) ?: return
        ReminderScheduler.cancelRepeats(context, key)
        if (intent.action == Notifications.ACTION_DONE) {
            // The notification was posted with the vehicle's id as its tag, so it must be cancelled with the same tag.
            NotificationManagerCompat.from(context).cancel(intent.getStringExtra(Notifications.EXTRA_VEHICLE_ID), key.hashCode())
        }
    }
}
