package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.ProviderInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderInputTest {
    @Test fun addsHttpsWhenMissing() = assertEquals("https://www.hpi.co.uk", ProviderInput.normaliseUrl("www.hpi.co.uk"))
    @Test fun keepsAnExistingScheme() = assertEquals("http://example.co.uk/check", ProviderInput.normaliseUrl("http://example.co.uk/check"))
    @Test fun trimsSpaces() = assertEquals("https://carwow.co.uk", ProviderInput.normaliseUrl("  carwow.co.uk  "))
    @Test fun rejectsAWordWithNoDot() = assertNull(ProviderInput.normaliseUrl("hello"))
    @Test fun rejectsSpacesInside() = assertNull(ProviderInput.normaliseUrl("my provider.com"))
    @Test fun rejectsEmpty() = assertNull(ProviderInput.normaliseUrl("   "))
}
