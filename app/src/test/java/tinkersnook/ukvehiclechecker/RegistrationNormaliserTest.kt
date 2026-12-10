package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegistrationNormaliserTest {
    @Test fun upperCasesAndStripsSpaces() = assertEquals("AB12CDE", RegistrationNormaliser.normalise(" ab12 cde "))
    @Test fun stripsHyphens() = assertEquals("A1", RegistrationNormaliser.normalise("a-1"))
    @Test fun keepsHistoricFormats() = assertEquals("ABC123A", RegistrationNormaliser.normalise("ABC 123A"))
    @Test fun keepsPersonalisedFormats() = assertEquals("K1NG", RegistrationNormaliser.normalise("K1 NG"))
    @Test fun rejectsBlank() = assertNull(RegistrationNormaliser.normalise("   "))
    @Test fun rejectsOtherCharacters() = assertNull(RegistrationNormaliser.normalise("AB12!CDE"))
    @Test fun rejectsTooLong() = assertNull(RegistrationNormaliser.normalise("ABCDEFGHI"))
    @Test fun formatsModernPlate() = assertEquals("AB12 CDE", RegistrationNormaliser.format("AB12CDE"))
    @Test fun leavesOtherPlatesAlone() = assertEquals("K1NG", RegistrationNormaliser.format("K1NG"))
}
