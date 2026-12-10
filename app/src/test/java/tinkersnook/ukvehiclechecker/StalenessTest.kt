package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.Staleness
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StalenessTest {
    private val day = 86_400_000L

    @Test fun freshWithinThirtyDays() = assertFalse(Staleness.isStale(0, 29 * day))
    @Test fun staleAfterThirtyDays() = assertTrue(Staleness.isStale(0, 31 * day))
}
