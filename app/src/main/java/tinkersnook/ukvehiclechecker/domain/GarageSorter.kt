package tinkersnook.ukvehiclechecker.domain

enum class GarageOrder { NEWEST_FIRST, MINE_FIRST }

enum class GarageFilter { ALL, MINE, SEARCHED }

data class GarageItem(
    val id: String,
    val registration: String?,
    val title: String,
    val isOwned: Boolean,
    val addedAt: Long,
    val motExpiry: String?,
    val isSample: Boolean,
)

object GarageSorter {
    /** MINE_FIRST puts cars marked as mine on top; within each group the newest added comes first. */
    fun apply(items: List<GarageItem>, order: GarageOrder, filter: GarageFilter): List<GarageItem> {
        val filtered = when (filter) {
            GarageFilter.ALL -> items
            GarageFilter.MINE -> items.filter { it.isOwned }
            GarageFilter.SEARCHED -> items.filter { !it.isOwned }
        }
        val newest = compareByDescending<GarageItem> { it.addedAt }
        return when (order) {
            GarageOrder.NEWEST_FIRST -> filtered.sortedWith(newest)
            GarageOrder.MINE_FIRST -> filtered.sortedWith(compareByDescending<GarageItem> { it.isOwned }.then(newest))
        }
    }
}
