package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.KeyDeadline
import tinkersnook.ukvehiclechecker.domain.KeyDeadlines
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyDeadlinesTest {
    private val utc = ZoneId.of("UTC")

    @Test fun secretExpiresTwoYearsAfterIssue() =
        assertEquals(LocalDate.of(2028, 10, 29), KeyDeadlines.due(KeyDeadline.SECRET_EXPIRY, LocalDate.of(2026, 10, 29), null, utc))

    @Test fun inactivityIsNinetyDaysAfterTheLastLookup() {
        val last = LocalDate.of(2026, 10, 29).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(LocalDate.of(2027, 1, 27), KeyDeadlines.due(KeyDeadline.INACTIVITY, null, last, utc))
    }

    @Test fun missingInputsGiveNoDeadline() {
        assertNull(KeyDeadlines.due(KeyDeadline.SECRET_EXPIRY, null, 1L, utc))
        assertNull(KeyDeadlines.due(KeyDeadline.INACTIVITY, LocalDate.now(), null, utc))
    }
}
