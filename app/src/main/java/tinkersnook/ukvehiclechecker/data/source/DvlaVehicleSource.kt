package tinkersnook.ukvehiclechecker.data.source

import tinkersnook.ukvehiclechecker.data.credentials.DvlaKeyStore
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

data class DvlaRecord(
    val registration: String,
    val taxStatus: String?,
    val taxDueDate: LocalDate?,
    val motStatus: String?,
    val motExpiryDate: LocalDate?,
    val make: String?,
    val yearOfManufacture: Int?,
    val engineCc: Int?,
    val co2Emissions: Int?,
    val fuel: String?,
    val colour: String?,
    val markedForExport: Boolean?,
    val lastV5cIssued: LocalDate?,
    /** First day of the month in monthOfFirstRegistration. */
    val firstRegistered: LocalDate?,
)

interface DvlaLookup {
    suspend fun lookup(registration: String): SourceResult<DvlaRecord>
}

/**
 * Reads the DVLA Vehicle Enquiry Service response. Field names are from one real response (a 2017 petrol car, taxed, MOT
 * valid). Every field is optional: DVLA leaves out what it does not hold, and a SORN vehicle has no tax due date.
 */
object DvlaJson {
    const val SOURCE_ID = "dvla_ves"

    fun parse(text: String, requestedRegistration: String): DvlaRecord {
        val o = JSONObject(text)
        return DvlaRecord(
            registration = o.text("registrationNumber") ?: requestedRegistration,
            taxStatus = o.text("taxStatus"),
            taxDueDate = date(o.text("taxDueDate")),
            motStatus = o.text("motStatus"),
            motExpiryDate = date(o.text("motExpiryDate")),
            make = o.text("make"),
            yearOfManufacture = o.text("yearOfManufacture")?.toIntOrNull(),
            engineCc = o.text("engineCapacity")?.toIntOrNull(),
            co2Emissions = o.text("co2Emissions")?.toIntOrNull(),
            fuel = o.text("fuelType"),
            colour = o.text("colour"),
            markedForExport = if (o.has("markedForExport") && !o.isNull("markedForExport")) o.optBoolean("markedForExport") else null,
            lastV5cIssued = date(o.text("dateOfLastV5CIssued")),
            firstRegistered = o.text("monthOfFirstRegistration")?.let { date("$it-01") },
        )
    }

    private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun date(value: String?): LocalDate? = value?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
}

/** Live DVLA lookup with the user's own key. Only DVLA's address ever receives the key. Nothing here logs the key or responses. */
class DvlaVehicleSource(
    private val keys: DvlaKeyStore,
    private val now: () -> Instant = { Instant.now() },
) : DvlaLookup {
    private class Response(val status: Int, val body: String)

    override suspend fun lookup(registration: String): SourceResult<DvlaRecord> {
        val key = keys.load() ?: return SourceResult.Unavailable(UnavailableReason.NOT_CONFIGURED)
        val response = post(registration, key) ?: return SourceResult.Unavailable(UnavailableReason.NETWORK_UNAVAILABLE)
        return when (response.status) {
            in 200..299 -> try {
                SourceResult.Success(DvlaJson.parse(response.body, registration), now())
            } catch (_: JSONException) {
                SourceResult.Failure("BAD_RESPONSE", retryable = false)
            }
            404 -> SourceResult.NotFound(now())
            400 -> SourceResult.Failure("INVALID_REGISTRATION", retryable = false)
            401, 403 -> SourceResult.Unavailable(UnavailableReason.AUTH_REQUIRED)
            429 -> SourceResult.Unavailable(UnavailableReason.RATE_LIMITED)
            in 500..599 -> SourceResult.Failure("DVLA_UNAVAILABLE", retryable = true)
            else -> SourceResult.Failure("DVLA_ERROR", retryable = false)
        }
    }

    private suspend fun post(registration: String, key: String): Response? = withContext(Dispatchers.IO) {
        try {
            val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("x-api-key", key)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            connection.outputStream.use { it.write(JSONObject().put("registrationNumber", registration).toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            connection.disconnect()
            Response(status, body)
        } catch (_: IOException) {
            null
        }
    }

    private companion object {
        // Worked from PowerShell with the owner's key (16 Nov 2026). Only this host ever receives the key.
        const val ENDPOINT = "https://driver-vehicle-licensing.api.gov.uk/vehicle-enquiry/v1/vehicles"
    }
}

/** Looks up only when a key is saved, and records what the lookup says about the key (works, rejected, last use). */
class SwitchingDvlaSource(
    private val settings: SettingsStore,
    private val live: DvlaVehicleSource,
) : DvlaLookup {
    override suspend fun lookup(registration: String): SourceResult<DvlaRecord> {
        if (settings.settings.first().dvlaStatus == "NOT_SET") return SourceResult.Unavailable(UnavailableReason.NOT_CONFIGURED)
        val result = live.lookup(registration)
        val at = System.currentTimeMillis()
        when {
            // A "not found" answer also shows DVLA accepted the key.
            result is SourceResult.Success || result is SourceResult.NotFound -> {
                settings.setDvlaStatus("ACTIVE", at)
                settings.setLastDvlaLookup(at)
            }
            result is SourceResult.Unavailable && result.reason == UnavailableReason.AUTH_REQUIRED -> settings.setDvlaStatus("NEEDS_ATTENTION", at)
        }
        return result
    }
}
