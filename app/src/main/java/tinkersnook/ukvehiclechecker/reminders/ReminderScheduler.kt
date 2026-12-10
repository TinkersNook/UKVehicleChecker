package tinkersnook.ukvehiclechecker.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import tinkersnook.ukvehiclechecker.data.local.VehicleDao
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.domain.DateResolver
import tinkersnook.ukvehiclechecker.domain.DateType
import tinkersnook.ukvehiclechecker.domain.PlanState
import tinkersnook.ukvehiclechecker.domain.ReminderHook
import tinkersnook.ukvehiclechecker.domain.ReminderLogic
import tinkersnook.ukvehiclechecker.domain.ReminderPlanner
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first

/**
 * Turns dates and reminder settings into WorkManager jobs. WorkManager timing is inexact and the OS may delay it,
 * so reminders are a convenience. Unverified on a device.
 */
class ReminderScheduler(
    private val context: Context,
    private val dao: VehicleDao,
    private val settings: SettingsStore,
) : ReminderHook {
    private val work get() = WorkManager.getInstance(context)

    override suspend fun reschedule(vehicleId: String) {
        work.cancelAllWorkByTag(vehicleTag(vehicleId))
        val defaults = settings.settings.first().reminders
        val attributes = dao.getAttributes(vehicleId)
        val choices = dao.getChoices(vehicleId)
        val rows = dao.getReminderSettings(vehicleId)
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        for (type in DateType.entries) {
            val due = DateResolver.forType(type, attributes, choices).date ?: continue
            val slots = ReminderLogic.effectiveSlots(rows, type, defaults)
            ReminderPlanner.plan(due, slots, defaults.delivery, zone, now)
                .filter { it.state == PlanState.PENDING }
                .forEach { planned ->
                    val key = key(vehicleId, type, planned.slot, due)
                    val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                        .setInitialDelay(Duration.between(now.toInstant(), planned.fireAt.toInstant()))
                        .setInputData(
                            workDataOf(
                                KEY_VEHICLE to vehicleId, KEY_TYPE to type.name, KEY_SLOT to planned.slot,
                                KEY_DUE to due.toString(), KEY_REPEATS_LEFT to -1,
                            ),
                        )
                        .addTag(vehicleTag(vehicleId))
                        .addTag(answerTag(key))
                        .build()
                    work.enqueueUniqueWork("fire:$key", ExistingWorkPolicy.REPLACE, request)
                }
        }
    }

    override suspend fun cancel(vehicleId: String) {
        work.cancelAllWorkByTag(vehicleTag(vehicleId))
        Notifications.dismissAll(context, vehicleId)
    }

    suspend fun rescheduleAll() {
        dao.getAllVehicleIds().forEach { reschedule(it) }
    }

    /** The date a reminder should currently count down to, or null when none is set or two dates conflict. */
    suspend fun currentDueDate(vehicleId: String, type: DateType): LocalDate? =
        DateResolver.forType(type, dao.getAttributes(vehicleId), dao.getChoices(vehicleId)).date

    companion object {
        const val KEY_VEHICLE = "vehicle"
        const val KEY_TYPE = "type"
        const val KEY_SLOT = "slot"
        const val KEY_DUE = "due"
        const val KEY_REPEATS_LEFT = "repeats_left"

        fun key(vehicleId: String, type: DateType, slot: Int, due: LocalDate) = "$vehicleId|${type.name}|$slot|$due"
        fun vehicleTag(vehicleId: String) = "vehicle:$vehicleId"
        fun answerTag(key: String) = "answer:$key"

        /** Called when a reminder is opened, marked done or swiped away. */
        fun cancelRepeats(context: Context, key: String) {
            WorkManager.getInstance(context).cancelAllWorkByTag(answerTag(key))
        }
    }
}
