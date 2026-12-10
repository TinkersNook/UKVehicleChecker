package tinkersnook.ukvehiclechecker.domain

import tinkersnook.ukvehiclechecker.data.local.ReminderSettingEntity

/** field is the VehicleAttribute field name that holds the date. */
enum class DateType(val field: String) {
    MOT("motExpiryDate"),
    TAX("taxDueDate"),
}

enum class OffsetUnit { DAYS, WEEKS, MONTHS }

enum class RepeatUnit { HOURS, DAYS }

data class ReminderSlot(val enabled: Boolean, val value: Int, val unit: OffsetUnit)

data class DeliveryTime(val hour: Int = 9, val minute: Int = 0)

data class RepeatSettings(
    val enabled: Boolean = true,
    val interval: Int = 1,
    val unit: RepeatUnit = RepeatUnit.DAYS,
    val maxRepeats: Int = 3,
)

val DEFAULT_SLOTS = listOf(
    ReminderSlot(true, 1, OffsetUnit.MONTHS),
    ReminderSlot(true, 1, OffsetUnit.WEEKS),
    ReminderSlot(true, 1, OffsetUnit.DAYS),
)

data class ReminderDefaults(
    val slots: List<ReminderSlot> = DEFAULT_SLOTS,
    val delivery: DeliveryTime = DeliveryTime(),
    val repeat: RepeatSettings = RepeatSettings(),
)

fun maxOffsetFor(unit: OffsetUnit): Int = when (unit) {
    OffsetUnit.DAYS -> 365
    OffsetUnit.WEEKS -> 52
    OffsetUnit.MONTHS -> 12
}

object ReminderLogic {
    /** Custom rows for this type if any exist, otherwise the global defaults. */
    fun effectiveSlots(rows: List<ReminderSettingEntity>, type: DateType, defaults: ReminderDefaults): List<ReminderSlot> {
        val mine = rows.filter { it.type == type.name }
        if (mine.isEmpty()) return defaults.slots
        return (1..3).map { s ->
            mine.firstOrNull { it.slot == s }?.let {
                ReminderSlot(it.enabled, it.offsetValue, runCatching { OffsetUnit.valueOf(it.offsetUnit) }.getOrDefault(OffsetUnit.DAYS))
            } ?: ReminderSlot(false, 1, OffsetUnit.DAYS)
        }
    }
}

/** Lets the repository ask for reminders to be rebuilt without knowing how they are scheduled. */
interface ReminderHook {
    suspend fun reschedule(vehicleId: String)
    suspend fun cancel(vehicleId: String)
}

object NoReminders : ReminderHook {
    override suspend fun reschedule(vehicleId: String) = Unit
    override suspend fun cancel(vehicleId: String) = Unit
}
