package tinkersnook.ukvehiclechecker.data.source

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads DVSA's vehicle response. Field names come from two real responses (a 2024 car with no MOT yet and a 2015 car with
 * ten tests). Every field is optional because the two responses differ. Values that have not been seen are not interpreted:
 * test results, defect types and odometer result types are kept as returned.
 */
object DvsaJson {
    private val london = ZoneId.of("Europe/London")

    fun parse(text: String, requestedRegistration: String): VehicleSourceRecord {
        val o = JSONObject(text)
        val tests = o.optJSONArray("motTests")?.let { readTests(it) }.orEmpty()
        return VehicleSourceRecord(
            sourceId = SOURCE_ID,
            registration = o.text("registration") ?: requestedRegistration,
            make = o.text("make"),
            model = o.text("model"),
            fuel = o.text("fuelType"),
            engineCc = o.text("engineSize")?.toIntOrNull(),
            firstRegistered = date(o.text("registrationDate")) ?: date(o.text("firstUsedDate")) ?: date(o.text("manufactureDate")),
            tests = tests,
            limitations = emptyList(),
            primaryColour = o.text("primaryColour"),
            modelYear = o.text("manufactureYear")?.toIntOrNull() ?: date(o.text("manufactureDate"))?.year,
            motTestDueDate = date(o.text("motTestDueDate")),
            outstandingRecall = o.text("hasOutstandingRecall"),
        )
    }

    private fun readTests(array: JSONArray): List<MotTestRecord> = (0 until array.length()).mapNotNull { i ->
        val t = array.optJSONObject(i) ?: return@mapNotNull null
        val testDate = completedDate(t.text("completedDate")) ?: return@mapNotNull null
        // Only trust the reading when the test says it was read. Other result types have not been seen.
        val resultType = t.text("odometerResultType")
        val reading = if (resultType == null || resultType == "READ") t.text("odometerValue")?.toIntOrNull() else null
        MotTestRecord(
            testDate = testDate,
            result = t.text("testResult") ?: "UNKNOWN",
            expiryDate = date(t.text("expiryDate")),
            odometer = reading,
            unit = t.text("odometerUnit")?.lowercase(),
            testId = t.text("motTestNumber"),
            defects = t.optJSONArray("defects")?.let { readDefects(it) }.orEmpty(),
        )
    }

    private fun readDefects(array: JSONArray): List<DefectRecord> = (0 until array.length()).mapNotNull { i ->
        val d = array.optJSONObject(i) ?: return@mapNotNull null
        val text = d.text("text") ?: return@mapNotNull null
        DefectRecord(type = d.text("type") ?: "UNKNOWN", text = text, dangerous = d.optBoolean("dangerous", false))
    }

    private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun date(value: String?): LocalDate? = value?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }

    /** completedDate is a UTC instant; the test date is the UK calendar date. */
    private fun completedDate(value: String?): LocalDate? {
        value ?: return null
        return runCatching { Instant.parse(value).atZone(london).toLocalDate() }.getOrNull() ?: date(value)
    }

    const val SOURCE_ID = "dvsa_mot"
}
