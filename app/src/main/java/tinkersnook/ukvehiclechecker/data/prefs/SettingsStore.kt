package tinkersnook.ukvehiclechecker.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import tinkersnook.ukvehiclechecker.domain.Appearance
import tinkersnook.ukvehiclechecker.domain.DeliveryTime
import tinkersnook.ukvehiclechecker.domain.GarageOrder
import tinkersnook.ukvehiclechecker.domain.OffsetUnit
import tinkersnook.ukvehiclechecker.domain.ReminderDefaults
import tinkersnook.ukvehiclechecker.domain.ReminderSlot
import tinkersnook.ukvehiclechecker.domain.RepeatSettings
import tinkersnook.ukvehiclechecker.domain.RepeatUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val garageOrder: GarageOrder = GarageOrder.NEWEST_FIRST,
    val reminders: ReminderDefaults = ReminderDefaults(),
    val notificationPromptShown: Boolean = false,
    /** NOT_SET, ACTIVE or NEEDS_ATTENTION. Describes the saved DVSA details; the details themselves are in CredentialStore. */
    val dvsaStatus: String = "NOT_SET",
    val dvsaCheckedAt: Long? = null,
    /** NOT_SET, SAVED (not yet used), ACTIVE or NEEDS_ATTENTION. The key itself is in DvlaKeyStore. */
    val dvlaStatus: String = "NOT_SET",
    val dvlaCheckedAt: Long? = null,
    /** Time of the last successful DVLA lookup; starts the 90-day inactivity count. */
    val lastDvlaLookupAt: Long? = null,
    /** ISO date the user said DVSA issued the details; used for the secret-expiry reminder later. */
    val secretIssuedOn: String? = null,
    /** Time of the last successful vehicle lookup; starts the 90-day inactivity count. */
    val lastLookupAt: Long? = null,
    val appearance: Appearance = Appearance.STANDARD,
    val providersSeeded: Boolean = false,
    /** ARGB ints chosen for the Custom appearance. */
    val customMain: Int = 0xFF0B6E74.toInt(),
    val customAlert: Int = 0xFFC62828.toInt(),
)

class SettingsStore(private val context: Context) {
    private val orderKey = stringPreferencesKey("garage_order")
    private val promptKey = booleanPreferencesKey("notification_prompt_shown")
    private val dvsaStatusKey = stringPreferencesKey("dvsa_status")
    private val dvsaCheckedKey = longPreferencesKey("dvsa_checked_at")
    private val dvlaStatusKey = stringPreferencesKey("dvla_status")
    private val dvlaCheckedKey = longPreferencesKey("dvla_checked_at")
    private val lastDvlaLookupKey = longPreferencesKey("last_dvla_lookup_at")
    private val issuedKey = stringPreferencesKey("secret_issued_on")
    private val lastLookupKey = longPreferencesKey("last_lookup_at")
    private val appearanceKey = stringPreferencesKey("appearance")
    private val providersSeededKey = booleanPreferencesKey("providers_seeded")
    private val customMainKey = intPreferencesKey("custom_main")
    private val customAlertKey = intPreferencesKey("custom_alert")
    private val hourKey = intPreferencesKey("delivery_hour")
    private val minuteKey = intPreferencesKey("delivery_minute")
    private val repeatEnabledKey = booleanPreferencesKey("repeat_enabled")
    private val repeatIntervalKey = intPreferencesKey("repeat_interval")
    private val repeatUnitKey = stringPreferencesKey("repeat_unit")
    private val repeatMaxKey = intPreferencesKey("repeat_max")

    private fun slotEnabled(i: Int) = booleanPreferencesKey("rem${i}_enabled")
    private fun slotValue(i: Int) = intPreferencesKey("rem${i}_value")
    private fun slotUnit(i: Int) = stringPreferencesKey("rem${i}_unit")

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        val base = ReminderDefaults()
        val slots = (0..2).map { i ->
            val d = base.slots[i]
            ReminderSlot(
                enabled = p[slotEnabled(i)] ?: d.enabled,
                value = p[slotValue(i)] ?: d.value,
                unit = runCatching { OffsetUnit.valueOf(p[slotUnit(i)].orEmpty()) }.getOrDefault(d.unit),
            )
        }
        val r = base.repeat
        AppSettings(
            garageOrder = runCatching { GarageOrder.valueOf(p[orderKey].orEmpty()) }.getOrDefault(GarageOrder.NEWEST_FIRST),
            notificationPromptShown = p[promptKey] ?: false,
            dvsaStatus = p[dvsaStatusKey] ?: "NOT_SET",
            dvsaCheckedAt = p[dvsaCheckedKey],
            dvlaStatus = p[dvlaStatusKey] ?: "NOT_SET",
            dvlaCheckedAt = p[dvlaCheckedKey],
            lastDvlaLookupAt = p[lastDvlaLookupKey],
            secretIssuedOn = p[issuedKey],
            lastLookupAt = p[lastLookupKey],
            providersSeeded = p[providersSeededKey] ?: false,
            appearance = runCatching { Appearance.valueOf(p[appearanceKey].orEmpty()) }.getOrDefault(Appearance.STANDARD),
            customMain = p[customMainKey] ?: 0xFF0B6E74.toInt(),
            customAlert = p[customAlertKey] ?: 0xFFC62828.toInt(),
            reminders = ReminderDefaults(
                slots = slots,
                delivery = DeliveryTime(p[hourKey] ?: base.delivery.hour, p[minuteKey] ?: base.delivery.minute),
                repeat = RepeatSettings(
                    enabled = p[repeatEnabledKey] ?: r.enabled,
                    interval = p[repeatIntervalKey] ?: r.interval,
                    unit = runCatching { RepeatUnit.valueOf(p[repeatUnitKey].orEmpty()) }.getOrDefault(r.unit),
                    maxRepeats = p[repeatMaxKey] ?: r.maxRepeats,
                ),
            ),
        )
    }

    suspend fun setGarageOrder(order: GarageOrder) { context.dataStore.edit { it[orderKey] = order.name } }
    suspend fun setDvsaStatus(status: String, checkedAt: Long?) {
        context.dataStore.edit {
            it[dvsaStatusKey] = status
            if (checkedAt != null) it[dvsaCheckedKey] = checkedAt else it.remove(dvsaCheckedKey)
        }
    }

    suspend fun setDvlaStatus(status: String, checkedAt: Long?) {
        context.dataStore.edit {
            it[dvlaStatusKey] = status
            if (checkedAt != null) it[dvlaCheckedKey] = checkedAt else it.remove(dvlaCheckedKey)
        }
    }

    suspend fun setLastDvlaLookup(at: Long?) {
        context.dataStore.edit { if (at != null) it[lastDvlaLookupKey] = at else it.remove(lastDvlaLookupKey) }
    }

    suspend fun markProvidersSeeded() { context.dataStore.edit { it[providersSeededKey] = true } }
    suspend fun setAppearance(a: Appearance) { context.dataStore.edit { it[appearanceKey] = a.name } }
    suspend fun setCustomMain(argb: Int) { context.dataStore.edit { it[customMainKey] = argb } }
    suspend fun setCustomAlert(argb: Int) { context.dataStore.edit { it[customAlertKey] = argb } }

    suspend fun setLastLookup(at: Long) {
        context.dataStore.edit { it[lastLookupKey] = at }
    }

    suspend fun setSecretIssuedOn(iso: String?) {
        context.dataStore.edit { if (iso != null) it[issuedKey] = iso else it.remove(issuedKey) }
    }

    suspend fun markNotificationPrompted() { context.dataStore.edit { it[promptKey] = true } }

    /** index is 0 to 2. */
    suspend fun setDefaultSlot(index: Int, slot: ReminderSlot) {
        context.dataStore.edit {
            it[slotEnabled(index)] = slot.enabled
            it[slotValue(index)] = slot.value
            it[slotUnit(index)] = slot.unit.name
        }
    }

    suspend fun setDelivery(time: DeliveryTime) {
        context.dataStore.edit { it[hourKey] = time.hour; it[minuteKey] = time.minute }
    }

    suspend fun setRepeat(repeat: RepeatSettings) {
        context.dataStore.edit {
            it[repeatEnabledKey] = repeat.enabled
            it[repeatIntervalKey] = repeat.interval
            it[repeatUnitKey] = repeat.unit.name
            it[repeatMaxKey] = repeat.maxRepeats
        }
    }
}
