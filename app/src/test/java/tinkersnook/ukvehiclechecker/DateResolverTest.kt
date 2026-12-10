package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.DateResolver
import tinkersnook.ukvehiclechecker.domain.DateSource
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DateResolverTest {
    private val a = LocalDate.of(2027, 4, 1)
    private val b = LocalDate.of(2027, 3, 1)

    @Test fun nothingSet() = assertEquals(DateSource.NONE, DateResolver.resolve(null, null, null).source)

    @Test fun sourceOnly() {
        val r = DateResolver.resolve(a, null, null)
        assertEquals(a, r.date); assertEquals(DateSource.SOURCE, r.source)
    }

    @Test fun userOnly() {
        val r = DateResolver.resolve(null, b, null)
        assertEquals(b, r.date); assertEquals(DateSource.USER, r.source)
    }

    @Test fun agreementUsesSource() {
        val r = DateResolver.resolve(a, a, null)
        assertEquals(DateSource.SOURCE, r.source); assertFalse(r.conflict)
    }

    @Test fun differenceIsAConflictWithNoDate() {
        val r = DateResolver.resolve(a, b, null)
        assertTrue(r.conflict); assertNull(r.date)
    }

    @Test fun keepMineAgainstSameSourceResolves() {
        val r = DateResolver.resolve(a, b, a)
        assertFalse(r.conflict); assertEquals(b, r.date); assertEquals(DateSource.USER, r.source)
    }

    @Test fun newSourceDateReopensTheConflict() =
        assertTrue(DateResolver.resolve(LocalDate.of(2028, 4, 1), b, a).conflict)
}
