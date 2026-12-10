package tinkersnook.ukvehiclechecker.domain

import tinkersnook.ukvehiclechecker.data.local.MotTestEntity

data class MileageFlag(val testDate: String, val previousTestDate: String, val mileage: Int, val previousMileage: Int)

object MileageCheck {
    /**
     * Flags a test whose mileage is lower than the previous test's. Derived by the app, not reported by DVSA,
     * and not proof of anything: readings can be mistyped. Tests without mileage, or whose unit differs from the
     * previous test's, are skipped.
     */
    fun flags(tests: List<MotTestEntity>): List<MileageFlag> {
        val ordered = tests.sortedBy { it.testDate }
        val flags = mutableListOf<MileageFlag>()
        for (i in 1 until ordered.size) {
            val prev = ordered[i - 1]
            val cur = ordered[i]
            val pm = prev.mileage
            val cm = cur.mileage
            if (pm == null || cm == null || prev.mileageUnit != cur.mileageUnit) continue
            if (cm < pm) flags += MileageFlag(cur.testDate, prev.testDate, cm, pm)
        }
        return flags
    }
}
