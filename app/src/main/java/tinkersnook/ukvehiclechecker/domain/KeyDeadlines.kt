package tinkersnook.ukvehiclechecker.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class KeyDeadline { SECRET_EXPIRY, INACTIVITY }

object KeyDeadlines {
    const val INACTIVITY_DAYS = 90L

    /**
     * Estimates only: DVSA does not report these dates. The secret lasts 2 years from the date the user entered; the key
     * is revoked after 90 days unused, counted from the last successful lookup (what counts as use is unverified).
     */
    fun due(kind: KeyDeadline, issuedOn: LocalDate?, lastLookupAt: Long?, zone: ZoneId): LocalDate? = when (kind) {
        KeyDeadline.SECRET_EXPIRY -> issuedOn?.plusYears(2)
        KeyDeadline.INACTIVITY -> lastLookupAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().plusDays(INACTIVITY_DAYS) }
    }
}
