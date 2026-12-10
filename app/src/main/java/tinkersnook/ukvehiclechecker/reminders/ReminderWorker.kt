package tinkersnook.ukvehiclechecker.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.domain.DateType
import tinkersnook.ukvehiclechecker.domain.RepeatUnit
import java.time.Duration
import java.time.LocalDate
import kotlinx.coroutines.flow.first

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val vehicleId = inputData.getString(ReminderScheduler.KEY_VEHICLE) ?: return Result.failure()
        val type = runCatching { DateType.valueOf(inputData.getString(ReminderScheduler.KEY_TYPE).orEmpty()) }.getOrNull()
            ?: return Result.failure()
        val slot = inputData.getInt(ReminderScheduler.KEY_SLOT, 1)
        val dueIso = inputData.getString(ReminderScheduler.KEY_DUE) ?: return Result.failure()
        val container = applicationContext.container

        // The date may have changed or become a conflict since this was scheduled.
        if (container.reminders.currentDueDate(vehicleId, type)?.toString() != dueIso) return Result.success()

        val due = LocalDate.parse(dueIso)
        val key = ReminderScheduler.key(vehicleId, type, slot, due)
        Notifications.post(applicationContext, key, vehicleId, type, container.repository.registrationOf(vehicleId), due)

        val repeat = container.settings.settings.first().reminders.repeat
        val sentinel = inputData.getInt(ReminderScheduler.KEY_REPEATS_LEFT, -1)
        val left = if (sentinel < 0) (if (repeat.enabled) repeat.maxRepeats else 0) else sentinel
        if (left > 0) {
            val delay = when (repeat.unit) {
                RepeatUnit.HOURS -> Duration.ofHours(repeat.interval.toLong())
                RepeatUnit.DAYS -> Duration.ofDays(repeat.interval.toLong())
            }
            val next = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delay)
                .setInputData(
                    workDataOf(
                        ReminderScheduler.KEY_VEHICLE to vehicleId, ReminderScheduler.KEY_TYPE to type.name,
                        ReminderScheduler.KEY_SLOT to slot, ReminderScheduler.KEY_DUE to dueIso,
                        ReminderScheduler.KEY_REPEATS_LEFT to left - 1,
                    ),
                )
                .addTag(ReminderScheduler.vehicleTag(vehicleId))
                .addTag(ReminderScheduler.answerTag(key))
                .build()
            // A distinct name per repeat so this running worker is never replaced by its own successor.
            WorkManager.getInstance(applicationContext).enqueueUniqueWork("repeat:$key:${left - 1}", ExistingWorkPolicy.REPLACE, next)
        }
        return Result.success()
    }
}
