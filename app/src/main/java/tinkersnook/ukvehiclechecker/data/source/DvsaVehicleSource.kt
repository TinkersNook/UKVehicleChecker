package tinkersnook.ukvehiclechecker.data.source

import tinkersnook.ukvehiclechecker.data.credentials.CredentialStore
import tinkersnook.ukvehiclechecker.data.credentials.DvsaTokenClient
import tinkersnook.ukvehiclechecker.data.credentials.TokenResult
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException

/**
 * Live DVSA lookup using the user's own saved details. The access token lives in memory only and is refreshed before it
 * expires or once after a token-expired answer. Nothing here logs credentials, tokens or responses.
 */
class DvsaVehicleSource(
    private val credentials: CredentialStore,
    private val tokens: DvsaTokenClient,
    private val now: () -> Instant = { Instant.now() },
) : VehicleDataSource {
    override val sourceId: String = DvsaJson.SOURCE_ID

    private class CachedToken(val value: String, val validUntil: Instant)

    @Volatile
    private var cached: CachedToken? = null

    private class Response(val status: Int, val body: String)

    override suspend fun lookup(registration: String): SourceResult<VehicleSourceRecord> {
        val c = credentials.load() ?: return SourceResult.Unavailable(UnavailableReason.NOT_CONFIGURED)
        repeat(2) { attempt ->
            val token = cached?.takeIf { now().isBefore(it.validUntil) }?.value ?: when (val r = tokens.requestToken(c)) {
                is TokenResult.Ok -> {
                    cached = CachedToken(r.accessToken, now().plusSeconds((r.expiresInSeconds - 60).coerceAtLeast(0).toLong()))
                    r.accessToken
                }
                is TokenResult.Rejected, TokenResult.InvalidUrl -> return SourceResult.Unavailable(UnavailableReason.AUTH_REQUIRED)
                TokenResult.NetworkError -> return SourceResult.Unavailable(UnavailableReason.NETWORK_UNAVAILABLE)
            }
            val response = fetch(registration, token, c.apiKey) ?: return SourceResult.Unavailable(UnavailableReason.NETWORK_UNAVAILABLE)
            when (DvsaErrors.classify(response.status, response.body)) {
                ResponseKind.OK -> return try {
                    SourceResult.Success(DvsaJson.parse(response.body, registration), now())
                } catch (_: JSONException) {
                    SourceResult.Failure("BAD_RESPONSE", retryable = false)
                }
                ResponseKind.NOT_FOUND -> return SourceResult.NotFound(now())
                ResponseKind.INVALID_REGISTRATION -> return SourceResult.Failure("INVALID_REGISTRATION", retryable = false)
                ResponseKind.TOKEN_EXPIRED -> {
                    cached = null
                    if (attempt == 1) return SourceResult.Unavailable(UnavailableReason.AUTH_REQUIRED)
                }
                ResponseKind.AUTH -> {
                    cached = null
                    return SourceResult.Unavailable(UnavailableReason.AUTH_REQUIRED)
                }
                ResponseKind.RATE_LIMITED -> return SourceResult.Unavailable(UnavailableReason.RATE_LIMITED)
                ResponseKind.RETRYABLE_FAILURE -> return SourceResult.Failure("DVSA_UNAVAILABLE", retryable = true)
                ResponseKind.FAILURE -> return SourceResult.Failure("DVSA_ERROR", retryable = false)
            }
        }
        return SourceResult.Failure("TOKEN_RETRY", retryable = true)
    }

    private suspend fun fetch(registration: String, token: String, apiKey: String): Response? = withContext(Dispatchers.IO) {
        try {
            val url = URL(BASE + URLEncoder.encode(registration, "UTF-8"))
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("X-API-Key", apiKey)
                setRequestProperty("Accept", "application/json")
            }
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            connection.disconnect()
            Response(status, body)
        } catch (_: IOException) {
            null
        }
    }

    private companion object {
        // Worked on the first live call (29 Oct 2026). Only this host ever receives the token and the API key.
        const val BASE = "https://history.mot.api.gov.uk/v1/trade/vehicles/registration/"
    }
}
