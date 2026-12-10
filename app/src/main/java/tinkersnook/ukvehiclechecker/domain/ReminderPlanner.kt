package tinkersnook.ukvehiclechecker.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class PlanState { PENDING, SKIPPED_PAST, MERGED }

data class PlannedReminder(val slot: Int, val fireAt: ZonedDateTime, val state: PlanState)

object ReminderPlanner {
    /** Months use calendar arithmetic: 1 month before 31 March is 28 (or 29) February. */
    fun fireAt(due: LocalDate, value: Int, unit: OffsetUnit, delivery: DeliveryTime, zone: ZoneId): ZonedDateTime {
        val date = when (unit) {
            OffsetUnit.DAYS -> due.minusDays(value.toLong())
            OffsetUnit.WEEKS -> due.minusWeeks(value.toLong())
            OffsetUnit.MONTHS -> due.minusMonths(value.toLong())
        }
        return ZonedDateTime.of(date, LocalTime.of(delivery.hour, delivery.minute), zone)
    }

    /** Only enabled slots appear. Past times are skipped; a second slot landing on the same instant is merged into the first. */
    fun plan(due: LocalDate, slots: List<ReminderSlot>, delivery: DeliveryTime, zone: ZoneId, now: ZonedDateTime): List<PlannedReminder> {
        val seen = mutableSetOf<Instant>()
        val out = mutableListOf<PlannedReminder>()
        slots.forEachIndexed { index, slot ->
            if (!slot.enabled) return@forEachIndexed
            val at = fireAt(due, slot.value, slot.unit, delivery, zone)
            val state = when {
                !at.isAfter(now) -> PlanState.SKIPPED_PAST
                !seen.add(at.toInstant()) -> PlanState.MERGED
                else -> PlanState.PENDING
            }
            out += PlannedReminder(index + 1, at, state)
        }
        return out
    }
}
