package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.DEFAULT_SLOTS
import tinkersnook.ukvehiclechecker.domain.DeliveryTime
import tinkersnook.ukvehiclechecker.domain.OffsetUnit
import tinkersnook.ukvehiclechecker.domain.PlanState
import tinkersnook.ukvehiclechecker.domain.ReminderPlanner
import tinkersnook.ukvehiclechecker.domain.ReminderSlot
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPlannerTest {
    private val zone = ZoneId.of("Europe/London")
    private val nine = DeliveryTime(9, 0)
    private val longAgo = ZonedDateTime.of(2020, 1, 1, 0, 0, 0, 0, zone)

    @Test fun monthBeforeEndOfMonthClamps() {
        val at = ReminderPlanner.fireAt(LocalDate.of(2026, 3, 31), 1, OffsetUnit.MONTHS, nine, zone)
        assertEquals(LocalDate.of(2026, 2, 28), at.toLocalDate())
        assertEquals(9, at.hour)
    }

    @Test fun weekAndDayOffsets() {
        val due = LocalDate.of(2027, 4, 1)
        assertEquals(LocalDate.of(2027, 3, 25), ReminderPlanner.fireAt(due, 1, OffsetUnit.WEEKS, nine, zone).toLocalDate())
        assertEquals(LocalDate.of(2027, 3, 31), ReminderPlanner.fireAt(due, 1, OffsetUnit.DAYS, nine, zone).toLocalDate())
    }

    @Test fun pastRemindersAreSkipped() {
        val now = ZonedDateTime.of(2026, 10, 29, 10, 0, 0, 0, zone)
        val plan = ReminderPlanner.plan(LocalDate.of(2026, 11, 1), DEFAULT_SLOTS, nine, zone, now)
        assertEquals(listOf(PlanState.SKIPPED_PAST, PlanState.SKIPPED_PAST, PlanState.PENDING), plan.map { it.state })
        assertEquals(LocalDate.of(2026, 10, 31), plan[2].fireAt.toLocalDate())
    }

    @Test fun sameInstantIsMerged() {
        val slots = listOf(ReminderSlot(true, 7, OffsetUnit.DAYS), ReminderSlot(true, 1, OffsetUnit.WEEKS), ReminderSlot(true, 1, OffsetUnit.DAYS))
        val plan = ReminderPlanner.plan(LocalDate.of(2027, 4, 1), slots, nine, zone, longAgo)
        assertEquals(listOf(PlanState.PENDING, PlanState.MERGED, PlanState.PENDING), plan.map { it.state })
    }

    @Test fun disabledSlotsAreOmitted() {
        val slots = listOf(ReminderSlot(false, 1, OffsetUnit.MONTHS), ReminderSlot(true, 1, OffsetUnit.DAYS))
        val plan = ReminderPlanner.plan(LocalDate.of(2027, 4, 1), slots, nine, zone, longAgo)
        assertEquals(1, plan.size)
        assertEquals(2, plan[0].slot)
        assertTrue(plan[0].state == PlanState.PENDING)
    }
}
