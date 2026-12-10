package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.data.source.DvlaJson
import tinkersnook.ukvehiclechecker.domain.DvlaKey
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DvlaJsonTest {
    // The shape of a real response from DVLA's Vehicle Enquiry Service (16 Nov 2026), with the registration masked.
    private val sample = """
        {"registrationNumber":"AB12CDE","taxStatus":"Taxed","taxDueDate":"2027-12-01","motStatus":"Valid","make":"VAUXHALL",
         "yearOfManufacture":2017,"engineCapacity":1399,"co2Emissions":128,"fuelType":"PETROL","markedForExport":false,
         "colour":"WHITE","typeApproval":"M1","dateOfLastV5CIssued":"2025-04-25","motExpiryDate":"2027-06-11",
         "wheelplan":"2 AXLE RIGID BODY","monthOfFirstRegistration":"2017-06"}
    """.trimIndent()

    @Test fun readsTheRealSample() {
        val r = DvlaJson.parse(sample, "AB12CDE")
        assertEquals("Taxed", r.taxStatus)
        assertEquals(LocalDate.of(2027, 12, 1), r.taxDueDate)
        assertEquals("Valid", r.motStatus)
        assertEquals(LocalDate.of(2027, 6, 11), r.motExpiryDate)
        assertEquals("VAUXHALL", r.make)
        assertEquals(2017, r.yearOfManufacture)
        assertEquals(1399, r.engineCc)
        assertEquals(128, r.co2Emissions)
        assertEquals("PETROL", r.fuel)
        assertEquals("WHITE", r.colour)
        assertEquals(false, r.markedForExport)
        assertEquals(LocalDate.of(2025, 4, 25), r.lastV5cIssued)
        assertEquals(LocalDate.of(2017, 6, 1), r.firstRegistered)
    }

    @Test fun aSornVehicleHasNoTaxDueDate() {
        val r = DvlaJson.parse("""{"registrationNumber":"AB12CDE","taxStatus":"SORN","motStatus":"Not valid"}""", "AB12CDE")
        assertEquals("SORN", r.taxStatus)
        assertNull(r.taxDueDate)
        assertNull(r.motExpiryDate)
        assertNull(r.make)
    }

    @Test fun unknownFieldsAreIgnoredAndTheRequestedRegistrationIsTheFallback() {
        val r = DvlaJson.parse("""{"taxStatus":"Taxed","somethingNew":{"a":1}}""", "XY99ZZZ")
        assertEquals("XY99ZZZ", r.registration)
        assertEquals("Taxed", r.taxStatus)
    }

    @Test fun keyCheckAcceptsAPlainKeyAndRefusesSpacesAndShortText() {
        assertTrue(DvlaKey.isPlausible("abcDEF1234567890abcDEF1234567890abcdef12"))
        assertTrue(DvlaKey.isPlausible("  abcDEF1234567890abcDEF12  "))
        assertFalse(DvlaKey.isPlausible("short"))
        assertFalse(DvlaKey.isPlausible("abcDEF1234567890 abcDEF1234567890"))
        assertFalse(DvlaKey.isPlausible(""))
    }
}
