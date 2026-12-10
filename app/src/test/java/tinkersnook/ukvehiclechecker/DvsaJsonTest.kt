package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.data.source.DvsaJson
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two JSON strings are trimmed copies of real DVSA responses supplied on 29 Oct 2026. */
class DvsaJsonTest {
    private val older = """
    {"registration":"YM64GBO","make":"SEAT","model":"IBIZA","firstUsedDate":"2015-01-31","fuelType":"Petrol",
     "primaryColour":"Grey","registrationDate":"2015-01-31","manufactureDate":"2015-01-31","engineSize":"1390",
     "hasOutstandingRecall":"Unknown",
     "motTests":[
      {"registrationAtTimeOfTest":"YM64GBO","motTestNumber":"415692818480","completedDate":"2026-10-05T16:26:08.000Z",
       "expiryDate":"2027-10-09","odometerValue":"69301","odometerUnit":"MI","odometerResultType":"READ","testResult":"PASSED",
       "dataSource":"DVSA","defects":[
         {"dangerous":false,"text":"Front Brake disc worn (1.1.14)","type":"ADVISORY"},
         {"dangerous":false,"text":"Front Windscreen damaged but not adversely affecting driver\u0027s view","type":"MINOR"}]},
      {"registrationAtTimeOfTest":"YM64GBO","motTestNumber":"553202038806","completedDate":"2025-10-08T13:07:08.000Z",
       "expiryDate":"2026-10-09","odometerValue":"64648","odometerUnit":"MI","odometerResultType":"READ","testResult":"PASSED",
       "dataSource":"DVSA","defects":[]}]}
    """.trimIndent()

    private val newCar = """
    {"registration":"BJ74TZY","make":"RENAULT","model":"CLIO TECHNO E-TECH HEV AUTO","fuelType":"Hybrid Electric (Clean)",
     "primaryColour":"Red","registrationDate":"2024-09-30","manufactureDate":"2024-09-30","manufactureYear":"2024",
     "motTestDueDate":"2027-09-29","hasOutstandingRecall":"Unknown"}
    """.trimIndent()

    @Test fun readsAnOlderVehicle() {
        val r = DvsaJson.parse(older, "YM64GBO")
        assertEquals("SEAT", r.make)
        assertEquals(1390, r.engineCc)
        assertEquals(LocalDate.of(2015, 1, 31), r.firstRegistered)
        assertEquals("Grey", r.primaryColour)
        assertEquals("Unknown", r.outstandingRecall)
        assertEquals(2, r.tests.size)
    }

    @Test fun readsATestAndItsDefects() {
        val t = DvsaJson.parse(older, "YM64GBO").tests[0]
        assertEquals(LocalDate.of(2026, 10, 5), t.testDate)
        assertEquals(LocalDate.of(2027, 10, 9), t.expiryDate)
        assertEquals(69_301, t.odometer)
        assertEquals("mi", t.unit)
        assertEquals("PASSED", t.result)
        assertEquals("415692818480", t.testId)
        assertEquals(listOf("ADVISORY", "MINOR"), t.defects.map { it.type })
        assertTrue(t.defects[1].text.contains("driver's view"))
    }

    @Test fun readsANewVehicleWithNoTests() {
        val r = DvsaJson.parse(newCar, "BJ74TZY")
        assertTrue(r.tests.isEmpty())
        assertEquals(LocalDate.of(2027, 9, 29), r.motTestDueDate)
        assertEquals(2024, r.modelYear)
        assertNull(r.engineCc)
    }

    @Test fun usesTheRequestedRegistrationWhenMissing() =
        assertEquals("AB12CDE", DvsaJson.parse("""{"make":"X"}""", "AB12CDE").registration)

    @Test fun ignoresMileageThatWasNotRead() {
        val json = """{"motTests":[{"completedDate":"2026-01-01T10:00:00.000Z","odometerValue":"123","odometerResultType":"NO_ODOMETER","testResult":"PASSED"}]}"""
        assertNull(DvsaJson.parse(json, "X").tests[0].odometer)
    }
}
