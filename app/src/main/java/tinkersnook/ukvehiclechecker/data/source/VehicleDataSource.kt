package tinkersnook.ukvehiclechecker.data.source

import java.time.LocalDate

data class DefectRecord(val type: String, val text: String, val dangerous: Boolean = false)

data class MotTestRecord(
    val testDate: LocalDate,
    val result: String,
    val expiryDate: LocalDate?,
    val odometer: Int?,
    val unit: String?,
    val testId: String?,
    val defects: List<DefectRecord> = emptyList(),
)

data class VehicleSourceRecord(
    val sourceId: String,
    val registration: String,
    val make: String?,
    val model: String?,
    val fuel: String?,
    val engineCc: Int?,
    val firstRegistered: LocalDate?,
    val tests: List<MotTestRecord>,
    val limitations: List<String>,
    val primaryColour: String? = null,
    val modelYear: Int? = null,
    /** First MOT due date, returned for vehicles that have not had a test yet. */
    val motTestDueDate: LocalDate? = null,
    /** DVSA's hasOutstandingRecall text, kept as returned. Only "Unknown" has been seen so far. */
    val outstandingRecall: String? = null,
)

interface VehicleDataSource {
    val sourceId: String
    suspend fun lookup(registration: String): SourceResult<VehicleSourceRecord>
}
