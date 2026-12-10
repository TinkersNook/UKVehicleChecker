package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.data.local.MotDefectEntity
import tinkersnook.ukvehiclechecker.data.local.MotTestEntity
import tinkersnook.ukvehiclechecker.domain.HistoryPatterns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryPatternsTest {
    private fun test(id: Long, date: String) = MotTestEntity(
        id = id, vehicleId = "v", sourceRecordId = 1, testDate = date, result = "PASSED",
        expiryDate = null, mileage = null, mileageUnit = null, testId = null,
    )

    private fun defect(testId: Long, type: String, text: String) = MotDefectEntity(motTestId = testId, type = type, text = text, dangerous = false)

    private val tests = listOf(test(1, "2020-09-29"), test(2, "2021-09-17"), test(3, "2022-10-10"), test(4, "2024-10-05"), test(5, "2026-10-05"))

    // Wording copied from a real DVSA response.
    private val defects = listOf(
        defect(1, "ADVISORY", "Nearside Front Tyre worn close to legal limit/worn on edge (5.2.3 (e))"),
        defect(1, "ADVISORY", "Offside Front Tyre worn close to legal limit/worn on edge (5.2.3 (e))"),
        defect(2, "ADVISORY", "Nearside Front Tyre worn close to legal limit/worn on edge (5.2.3 (e))"),
        defect(3, "MINOR", "Front Windscreen damaged but not adversely affecting driver's view (3.2 (a) (i))"),
        defect(4, "MINOR", "Front Windscreen damaged but not adversely affecting driver's view (3.2 (a) (i))"),
        defect(5, "ADVISORY", "Front Brake disc worn, pitted or scored, but not seriously weakened both (1.1.14 (a) (ii))"),
        defect(4, "ADVISORY", "Rear brake application uneven"),
        defect(2, "ADVISORY", "Rear brake application uneven"),
    )

    @Test fun findsItemsThatRepeatAcrossTests() {
        val found = HistoryPatterns.find(tests, defects)
        assertEquals(setOf("5.2.3", "3.2", ""), found.map { it.code }.toSet())
        assertTrue(found.all { it.tests >= 2 })
    }

    @Test fun twoDefectsInOneTestCountOnce() {
        val tyres = HistoryPatterns.find(tests, defects).first { it.code == "5.2.3" }
        assertEquals(2, tyres.tests)
        assertEquals(3, tyres.occurrences.size)
    }

    @Test fun ignoresItemsSeenOnce() =
        assertTrue(HistoryPatterns.find(tests, defects).none { it.code == "1.1.14" })

    @Test fun namesTheCategoryAndTrimsTheCode() {
        val tyres = HistoryPatterns.find(tests, defects).first { it.code == "5.2.3" }
        assertEquals("Wheels, tyres and suspension", tyres.category)
        assertEquals("Nearside Front Tyre worn close to legal limit/worn on edge", tyres.label)
    }

    @Test fun groupsUnnumberedWordingByExactText() {
        val brake = HistoryPatterns.find(tests, defects).first { it.code == "" }
        assertEquals("Rear brake application uneven", brake.label)
        assertEquals("Other", brake.category)
    }

    @Test fun noDefectsGivesNothing() = assertTrue(HistoryPatterns.find(tests, emptyList()).isEmpty())
}
