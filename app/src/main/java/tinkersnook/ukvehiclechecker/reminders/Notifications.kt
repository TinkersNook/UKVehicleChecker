package tinkersnook.ukvehiclechecker.reminders

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import tinkersnook.ukvehiclechecker.MainActivity
import tinkersnook.ukvehiclechecker.domain.DateType
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object Notifications {
    @SuppressLint("MissingPermission")
    fun postSimple(context: Context, key: String, title: String, body: String) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        ensureChannel(context)
        val id = key.hashCode()
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_ANSWER_KEY, key),
            flags,
        )
        fun broadcast(action: String, code: Int) = PendingIntent.getBroadcast(
            context, code,
            Intent(context, ReminderActionReceiver::class.java).setAction(action).putExtra(EXTRA_ANSWER_KEY, key),
            flags,
        )
        manager.notify(
            id,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(open)
                .addAction(0, "Done", broadcast(ACTION_DONE, id + 1))
                .setDeleteIntent(broadcast(ACTION_DISMISSED, id + 2))
                .build(),
        )
    }

    const val CHANNEL_ID = "reminders"
    const val ACTION_DONE = "tinkersnook.ukvehiclechecker.REMINDER_DONE"
    const val ACTION_DISMISSED = "tinkersnook.ukvehiclechecker.REMINDER_DISMISSED"
    const val EXTRA_ANSWER_KEY = "answer_key"
    const val EXTRA_VEHICLE_ID = "vehicle_id"

    /** Removes every reminder notification still showing for a vehicle (each is tagged with the vehicle's id). */
    fun dismissAll(context: Context, vehicleId: String) {
        val manager = context.getSystemService(android.app.NotificationManager::class.java) ?: return
        manager.activeNotifications.filter { it.tag == vehicleId }.forEach { manager.cancel(it.tag, it.id) }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun post(context: Context, key: String, vehicleId: String, type: DateType, registration: String?, due: LocalDate) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        ensureChannel(context)
        val id = key.hashCode()
        val days = ChronoUnit.DAYS.between(LocalDate.now(), due)
        val whenText = when {
            days > 1 -> "in $days days"
            days == 1L -> "tomorrow"
            days == 0L -> "today"
            else -> "${-days} days ago"
        }
        val dueText = due.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK))
        val reg = registration?.let { RegistrationNormaliser.format(it) } ?: "Your vehicle"
        val past = days < 0
        val (title, body) = when (type) {
            DateType.MOT -> (if (past) "MOT expired" else "MOT due soon") to "$reg: MOT ${if (past) "expired" else "expires"} $whenText ($dueText)."
            DateType.TAX -> (if (past) "Tax was due" else "Tax due soon") to "$reg: tax ${if (past) "was due" else "is due"} $whenText ($dueText)."
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_VEHICLE_ID, vehicleId).putExtra(EXTRA_ANSWER_KEY, key),
            flags,
        )
        fun broadcast(action: String, code: Int) = PendingIntent.getBroadcast(
            context, code,
            Intent(context, ReminderActionReceiver::class.java).setAction(action).putExtra(EXTRA_ANSWER_KEY, key).putExtra(EXTRA_VEHICLE_ID, vehicleId),
            flags,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Done", broadcast(ACTION_DONE, id + 1))
            .setDeleteIntent(broadcast(ACTION_DISMISSED, id + 2))
            .build()
        manager.notify(vehicleId, id, notification)
    }
}
