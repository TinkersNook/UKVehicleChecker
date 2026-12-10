package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.data.local.MotTestEntity
import tinkersnook.ukvehiclechecker.domain.MileageCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MileageCheckTest {
    private fun t(date: String, miles: Int?, unit: String? = "mi") = MotTestEntity(
        vehicleId = "v", sourceRecordId = 1, testDate = date, result = "PASS", expiryDate = null,
        mileage = miles, mileageUnit = unit, testId = null,
    )

    @Test fun flagsADecrease() {
        val flags = MileageCheck.flags(listOf(t("2026-04-02", 82_410), t("2025-04-02", 61_900), t("2024-04-02", 74_000)))
        assertEquals(1, flags.size)
        assertEquals("2025-04-02", flags[0].testDate)
        assertEquals(74_000, flags[0].previousMileage)
    }

    @Test fun noFlagWhenIncreasing() =
        assertTrue(MileageCheck.flags(listOf(t("2026-04-02", 3), t("2025-04-02", 2), t("2024-04-02", 1))).isEmpty())

    @Test fun equalMileageIsNotFlagged() =
        assertTrue(MileageCheck.flags(listOf(t("2025-04-02", 5), t("2024-04-02", 5))).isEmpty())

    @Test fun missingMileageIsSkipped() =
        assertTrue(MileageCheck.flags(listOf(t("2026-04-02", 10), t("2025-04-02", null), t("2024-04-02", 20))).isEmpty())

    @Test fun unitChangeIsSkipped() =
        assertTrue(MileageCheck.flags(listOf(t("2025-04-02", 10, "km"), t("2024-04-02", 20, "mi"))).isEmpty())
}
