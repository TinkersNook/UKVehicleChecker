package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.ChecklistBuilder
import tinkersnook.ukvehiclechecker.domain.DefectPattern
import tinkersnook.ukvehiclechecker.domain.MileageFlag
import tinkersnook.ukvehiclechecker.domain.PatternOccurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistBuilderTest {
    private val pattern = DefectPattern(
        "5.2.3", "Wheels, tyres and suspension", "Front Tyre worn close to legal limit",
        listOf(PatternOccurrence("2021-09-17", "ADVISORY"), PatternOccurrence("2020-09-29", "ADVISORY")),
    )

    @Test fun staticItemsAlwaysPresentAndKeysAreUnique() {
        val items = ChecklistBuilder.build(emptyList(), emptyList(), recallUnclear = false)
        // The paid-check item is always added to the history section.
        assertEquals(ChecklistBuilder.staticItems.size + 1, items.size)
        assertEquals(items.size, items.map { it.key }.toSet().size)
    }

    @Test fun addsHistoryItemsForPatternsMileageAndRecalls() {
        val items = ChecklistBuilder.build(listOf(pattern), listOf(MileageFlag("2025-04-02", "2024-04-02", 61_900, 74_000)), true)
        val history = items.filter { it.section == ChecklistBuilder.HISTORY }
        assertEquals(4, history.size)
        assertTrue(history.any { it.key == "hist.paid" })
        assertTrue(history.any { it.key == "hist.mileage.2025-04-02" })
        assertTrue(history.any { it.key == "hist.recall" })
    }

    @Test fun onlyThePaidCheckItemWhenNothingToAsk() =
        assertEquals(
            listOf("hist.paid"),
            ChecklistBuilder.build(emptyList(), emptyList(), false).filter { it.section == ChecklistBuilder.HISTORY }.map { it.key },
        )

    @Test fun buyingSectionComesLastAndHasItems() {
        assertEquals(ChecklistBuilder.BUYING, ChecklistBuilder.sections.last())
        assertTrue(ChecklistBuilder.staticItems.count { it.section == ChecklistBuilder.BUYING } >= 10)
    }
}
