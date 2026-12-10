package tinkersnook.ukvehiclechecker.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.domain.KeyDeadline
import tinkersnook.ukvehiclechecker.domain.RepeatUnit
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

class KeyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val kind = runCatching { KeyDeadline.valueOf(inputData.getString(KeyReminderScheduler.KEY_KIND).orEmpty()) }.getOrNull()
            ?: return Result.failure()
        val slot = inputData.getInt(KeyReminderScheduler.KEY_SLOT, 1)
        val dueIso = inputData.getString(KeyReminderScheduler.KEY_DUE) ?: return Result.failure()
        val container = applicationContext.container

        // The deadline moves after every successful lookup, so check this reminder is still current.
        if (container.keyReminders.currentDue(kind)?.toString() != dueIso) return Result.success()

        val due = LocalDate.parse(dueIso)
        val key = KeyReminderScheduler.key(kind, slot, due)
        val dueText = due.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK))
        when (kind) {
            KeyDeadline.INACTIVITY -> Notifications.postSimple(
                applicationContext, key, "DVSA key may lapse",
                "Your DVSA key may be revoked around $dueText if it is not used. Search a registration to keep it active, or let it lapse.",
            )
            KeyDeadline.SECRET_EXPIRY -> Notifications.postSimple(
                applicationContext, key, "DVSA secret expires soon",
                "Your DVSA client secret expires around $dueText. Renew it with DVSA, or let it lapse.",
            )
        }

        val repeat = container.settings.settings.first().reminders.repeat
        val sentinel = inputData.getInt(KeyReminderScheduler.KEY_REPEATS_LEFT, -1)
        val left = if (sentinel < 0) (if (repeat.enabled) repeat.maxRepeats else 0) else sentinel
        if (left > 0) {
            val delay = when (repeat.unit) {
                RepeatUnit.HOURS -> Duration.ofHours(repeat.interval.toLong())
                RepeatUnit.DAYS -> Duration.ofDays(repeat.interval.toLong())
            }
            val next = OneTimeWorkRequestBuilder<KeyReminderWorker>()
                .setInitialDelay(delay)
                .setInputData(
                    workDataOf(
                        KeyReminderScheduler.KEY_KIND to kind.name, KeyReminderScheduler.KEY_SLOT to slot,
                        KeyReminderScheduler.KEY_DUE to dueIso, KeyReminderScheduler.KEY_REPEATS_LEFT to left - 1,
                    ),
                )
                .addTag(KeyReminderScheduler.TAG)
                .addTag(ReminderScheduler.answerTag(key))
                .build()
            WorkManager.getInstance(applicationContext).enqueueUniqueWork("key-repeat:$key:${left - 1}", ExistingWorkPolicy.REPLACE, next)
        }
        return Result.success()
    }
}
