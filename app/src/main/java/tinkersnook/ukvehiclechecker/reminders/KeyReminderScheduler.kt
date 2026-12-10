package tinkersnook.ukvehiclechecker.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import tinkersnook.ukvehiclechecker.data.prefs.AppSettings
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.domain.KeyDeadline
import tinkersnook.ukvehiclechecker.domain.KeyDeadlines
import tinkersnook.ukvehiclechecker.domain.PlanState
import tinkersnook.ukvehiclechecker.domain.ReminderPlanner
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first

/** Reminders about the DVSA key lapsing. They use the default reminder offsets. Letting a key lapse is allowed. */
class KeyReminderScheduler(private val context: Context, private val settings: SettingsStore) {
    private val work get() = WorkManager.getInstance(context)

    suspend fun reschedule() {
        work.cancelAllWorkByTag(TAG)
        val s = settings.settings.first()
        if (s.dvsaStatus == "NOT_SET") return
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        for (kind in KeyDeadline.entries) {
            val due = dueFor(kind, s) ?: continue
            ReminderPlanner.plan(due, s.reminders.slots, s.reminders.delivery, zone, now)
                .filter { it.state == PlanState.PENDING }
                .forEach { planned ->
                    val key = key(kind, planned.slot, due)
                    val request = OneTimeWorkRequestBuilder<KeyReminderWorker>()
                        .setInitialDelay(Duration.between(now.toInstant(), planned.fireAt.toInstant()))
                        .setInputData(workDataOf(KEY_KIND to kind.name, KEY_SLOT to planned.slot, KEY_DUE to due.toString(), KEY_REPEATS_LEFT to -1))
                        .addTag(TAG)
                        .addTag(ReminderScheduler.answerTag(key))
                        .build()
                    work.enqueueUniqueWork("key-fire:$key", ExistingWorkPolicy.REPLACE, request)
                }
        }
    }

    suspend fun currentDue(kind: KeyDeadline): LocalDate? {
        val s = settings.settings.first()
        return if (s.dvsaStatus == "NOT_SET") null else dueFor(kind, s)
    }

    private fun dueFor(kind: KeyDeadline, s: AppSettings): LocalDate? = KeyDeadlines.due(
        kind, s.secretIssuedOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, s.lastLookupAt, ZoneId.systemDefault(),
    )

    companion object {
        const val TAG = "dvsa-key"
        const val KEY_KIND = "kind"
        const val KEY_SLOT = "slot"
        const val KEY_DUE = "due"
        const val KEY_REPEATS_LEFT = "repeats_left"
        fun key(kind: KeyDeadline, slot: Int, due: LocalDate) = "dvsa|${kind.name}|$slot|$due"
    }
}
