package tinkersnook.ukvehiclechecker.data.credentials

import java.net.URI

object CredentialValidator {
    private val tokenPath = Regex("^/[^/]+/oauth2/v2\\.0/token$")

    /**
     * The client secret is only ever sent to this address, so a pasted look-alike must be refused. The pattern is
     * from DVSA's authentication page. Check it against your own email: if DVSA's differs, this is the line to change.
     */
    fun isValidTokenUrl(url: String): Boolean {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        return uri.scheme == "https" &&
            uri.host == "login.microsoftonline.com" &&
            uri.port == -1 &&
            uri.userInfo == null &&
            uri.rawQuery == null &&
            tokenPath.matches(uri.rawPath.orEmpty())
    }

    fun allFilled(c: DvsaCredentials) =
        listOf(c.clientId, c.clientSecret, c.scope, c.tokenUrl, c.apiKey).all { it.isNotBlank() }
}
