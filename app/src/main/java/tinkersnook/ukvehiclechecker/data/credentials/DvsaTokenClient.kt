package tinkersnook.ukvehiclechecker.data.credentials

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface TokenResult {
    data class Ok(val accessToken: String, val expiresInSeconds: Int) : TokenResult
    data class Rejected(val code: String) : TokenResult
    data object NetworkError : TokenResult
    data object InvalidUrl : TokenResult
}

/** Requests an access token the way DVSA's authentication page describes. The caller keeps it in memory only. */
class DvsaTokenClient {
    suspend fun requestToken(c: DvsaCredentials): TokenResult = withContext(Dispatchers.IO) {
        if (!CredentialValidator.isValidTokenUrl(c.tokenUrl)) return@withContext TokenResult.InvalidUrl
        try {
            val connection = (URL(c.tokenUrl.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            val body = listOf(
                "grant_type" to "client_credentials",
                "client_id" to c.clientId,
                "client_secret" to c.clientSecret,
                "scope" to c.scope,
            ).joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val text = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            connection.disconnect()
            if (status in 200..299) {
                val json = JSONObject(text)
                if (json.optString("access_token").isNotEmpty()) TokenResult.Ok(json.optString("access_token"), json.optInt("expires_in", 0))
                else TokenResult.Rejected("NO_TOKEN")
            } else {
                val error = runCatching { JSONObject(text).optString("error") }.getOrDefault("")
                TokenResult.Rejected(error.ifEmpty { "HTTP_$status" })
            }
        } catch (_: IOException) {
            TokenResult.NetworkError
        } catch (_: org.json.JSONException) {
            TokenResult.Rejected("BAD_RESPONSE")
        }
    }
}
