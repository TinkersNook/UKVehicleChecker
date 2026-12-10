package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.data.source.DvsaErrors
import tinkersnook.ukvehiclechecker.data.source.ResponseKind
import org.junit.Assert.assertEquals
import org.junit.Test

class DvsaErrorsTest {
    @Test fun okIsOk() = assertEquals(ResponseKind.OK, DvsaErrors.classify(200, ""))
    @Test fun notFoundCode() = assertEquals(ResponseKind.NOT_FOUND, DvsaErrors.classify(404, """{"errorCode":"MOTH-NF-01"}"""))
    @Test fun invalidRegistrationCode() = assertEquals(ResponseKind.INVALID_REGISTRATION, DvsaErrors.classify(400, "MOTH-IV-03"))
    @Test fun expiredTokenCode() = assertEquals(ResponseKind.TOKEN_EXPIRED, DvsaErrors.classify(401, "MOTH-FB-02"))
    @Test fun badKeyCode() = assertEquals(ResponseKind.AUTH, DvsaErrors.classify(403, "MOTH-FB-01"))
    @Test fun dailyLimitCode() = assertEquals(ResponseKind.RATE_LIMITED, DvsaErrors.classify(429, "MOTH-RL-01"))
    @Test fun unknownFailureCode() = assertEquals(ResponseKind.RETRYABLE_FAILURE, DvsaErrors.classify(500, "MOTH-UN-01"))
    @Test fun statusFallbacks() {
        assertEquals(ResponseKind.NOT_FOUND, DvsaErrors.classify(404, ""))
        assertEquals(ResponseKind.AUTH, DvsaErrors.classify(401, ""))
        assertEquals(ResponseKind.RATE_LIMITED, DvsaErrors.classify(429, ""))
        assertEquals(ResponseKind.RETRYABLE_FAILURE, DvsaErrors.classify(503, ""))
        assertEquals(ResponseKind.FAILURE, DvsaErrors.classify(418, ""))
    }
    @Test fun unlistedCodeIsAFailure() = assertEquals(ResponseKind.FAILURE, DvsaErrors.classify(400, "MOTH-ZZ-99"))
}
