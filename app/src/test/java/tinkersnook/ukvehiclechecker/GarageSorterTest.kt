package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.GarageFilter
import tinkersnook.ukvehiclechecker.domain.GarageItem
import tinkersnook.ukvehiclechecker.domain.GarageOrder
import tinkersnook.ukvehiclechecker.domain.GarageSorter
import org.junit.Assert.assertEquals
import org.junit.Test

class GarageSorterTest {
    private fun item(id: String, owned: Boolean, addedAt: Long) =
        GarageItem(id, id, id, owned, addedAt, null, true)

    private val items = listOf(item("old-mine", true, 1), item("new-searched", false, 4), item("mid-mine", true, 2), item("mid-searched", false, 3))

    @Test fun newestFirstIgnoresOwnership() =
        assertEquals(listOf("new-searched", "mid-searched", "mid-mine", "old-mine"),
            GarageSorter.apply(items, GarageOrder.NEWEST_FIRST, GarageFilter.ALL).map { it.id })

    @Test fun mineFirstPutsOwnedOnTopThenNewest() =
        assertEquals(listOf("mid-mine", "old-mine", "new-searched", "mid-searched"),
            GarageSorter.apply(items, GarageOrder.MINE_FIRST, GarageFilter.ALL).map { it.id })

    @Test fun mineFilterKeepsOnlyOwned() =
        assertEquals(listOf("mid-mine", "old-mine"),
            GarageSorter.apply(items, GarageOrder.NEWEST_FIRST, GarageFilter.MINE).map { it.id })

    @Test fun searchedFilterKeepsOnlyNotOwned() =
        assertEquals(listOf("new-searched", "mid-searched"),
            GarageSorter.apply(items, GarageOrder.NEWEST_FIRST, GarageFilter.SEARCHED).map { it.id })
}
