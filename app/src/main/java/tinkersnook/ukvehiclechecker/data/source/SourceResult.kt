package tinkersnook.ukvehiclechecker.data.source

import java.time.Instant

sealed interface SourceResult<out T> {
    data class Success<T>(val data: T, val checkedAt: Instant, val sourceUpdatedAt: Instant? = null) : SourceResult<T>

    /** Source reached; it has no record for a vehicle it should cover. */
    data class NotFound(val checkedAt: Instant) : SourceResult<Nothing>

    /** Absence of a record is expected for this vehicle. */
    data class NotApplicable(val reason: NotApplicableReason, val checkedAt: Instant) : SourceResult<Nothing>

    data class Unavailable(val reason: UnavailableReason) : SourceResult<Nothing>

    data class Failure(val code: String, val retryable: Boolean) : SourceResult<Nothing>
}

enum class NotApplicableReason { NOT_YET_DUE, EXEMPT, OUT_OF_COVERAGE }

enum class UnavailableReason {
    NOT_CONFIGURED,
    AUTH_REQUIRED,
    TERMS_UNCONFIRMED,
    RATE_LIMITED,
    NETWORK_UNAVAILABLE,
    SOURCE_UNAVAILABLE,
}
