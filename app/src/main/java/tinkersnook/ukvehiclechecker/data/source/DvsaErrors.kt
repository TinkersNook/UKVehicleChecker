package tinkersnook.ukvehiclechecker.data.source

enum class ResponseKind { OK, NOT_FOUND, INVALID_REGISTRATION, TOKEN_EXPIRED, AUTH, RATE_LIMITED, RETRYABLE_FAILURE, FAILURE }

/**
 * Maps a response to a kind using the codes on DVSA's error code page. The shape of the error body has not been seen,
 * so the code is searched for in the text, with the HTTP status as the fallback.
 */
object DvsaErrors {
    private val code = Regex("MOTH-[A-Z]{2}-\\d{2}")

    fun classify(status: Int, body: String): ResponseKind {
        if (status in 200..299) return ResponseKind.OK
        return when (code.find(body)?.value) {
            "MOTH-NF-01" -> ResponseKind.NOT_FOUND
            "MOTH-IV-03" -> ResponseKind.INVALID_REGISTRATION
            "MOTH-FB-02" -> ResponseKind.TOKEN_EXPIRED
            "MOTH-UA-01", "MOTH-FB-01", "MOTH-FB-03", "MOTH-FB-04" -> ResponseKind.AUTH
            "MOTH-RL-01", "MOTH-RL-02" -> ResponseKind.RATE_LIMITED
            "MOTH-UN-01" -> ResponseKind.RETRYABLE_FAILURE
            null -> when (status) {
                404 -> ResponseKind.NOT_FOUND
                401, 403 -> ResponseKind.AUTH
                429 -> ResponseKind.RATE_LIMITED
                in 500..599 -> ResponseKind.RETRYABLE_FAILURE
                else -> ResponseKind.FAILURE
            }
            else -> ResponseKind.FAILURE
        }
    }
}
