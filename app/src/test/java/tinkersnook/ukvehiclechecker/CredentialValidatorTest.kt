package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.data.credentials.CredentialValidator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialValidatorTest {
    private val good = "https://login.microsoftonline.com/11111111-2222-3333-4444-555555555555/oauth2/v2.0/token"

    @Test fun acceptsTheDocumentedPattern() = assertTrue(CredentialValidator.isValidTokenUrl(good))
    @Test fun acceptsSurroundingSpaces() = assertTrue(CredentialValidator.isValidTokenUrl("  $good  "))
    @Test fun rejectsPlainHttp() = assertFalse(CredentialValidator.isValidTokenUrl(good.replace("https", "http")))
    @Test fun rejectsOtherHosts() = assertFalse(CredentialValidator.isValidTokenUrl("https://evil.example/t/oauth2/v2.0/token"))
    @Test fun rejectsLookAlikeSubdomain() =
        assertFalse(CredentialValidator.isValidTokenUrl("https://login.microsoftonline.com.evil.example/t/oauth2/v2.0/token"))
    @Test fun rejectsUserInfoTrick() =
        assertFalse(CredentialValidator.isValidTokenUrl("https://login.microsoftonline.com@evil.example/t/oauth2/v2.0/token"))
    @Test fun rejectsAPort() = assertFalse(CredentialValidator.isValidTokenUrl("https://login.microsoftonline.com:8443/t/oauth2/v2.0/token"))
    @Test fun rejectsAQueryString() = assertFalse(CredentialValidator.isValidTokenUrl("$good?x=1"))
    @Test fun rejectsAWrongPath() = assertFalse(CredentialValidator.isValidTokenUrl("https://login.microsoftonline.com/t/other"))
    @Test fun rejectsGarbage() = assertFalse(CredentialValidator.isValidTokenUrl("not a url"))
}
