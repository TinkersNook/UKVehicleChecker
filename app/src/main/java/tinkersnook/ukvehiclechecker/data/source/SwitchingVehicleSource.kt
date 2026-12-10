package tinkersnook.ukvehiclechecker.data.source

import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.reminders.KeyReminderScheduler
import kotlinx.coroutines.flow.first

/** Looks up with the saved DVSA details and records what the lookup says about them (works, rejected, last use). */
class SwitchingVehicleSource(
    private val settings: SettingsStore,
    private val live: DvsaVehicleSource,
    private val keyReminders: KeyReminderScheduler,
) : VehicleDataSource {
    override val sourceId: String = "lookup"

    override suspend fun lookup(registration: String): SourceResult<VehicleSourceRecord> {
        if (settings.settings.first().dvsaStatus == "NOT_SET") return SourceResult.Unavailable(UnavailableReason.NOT_CONFIGURED)
        val result = live.lookup(registration)
        val now = System.currentTimeMillis()
        when {
            result is SourceResult.Success -> {
                settings.setLastLookup(now)
                settings.setDvsaStatus("ACTIVE", now)
                keyReminders.reschedule()
            }
            result is SourceResult.Unavailable && result.reason == UnavailableReason.AUTH_REQUIRED ->
                settings.setDvsaStatus("NEEDS_ATTENTION", now)
        }
        return result
    }
}
