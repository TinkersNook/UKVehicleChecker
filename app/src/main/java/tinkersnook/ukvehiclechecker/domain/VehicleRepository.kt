package tinkersnook.ukvehiclechecker.domain

import androidx.room.withTransaction
import tinkersnook.ukvehiclechecker.data.local.AppDatabase
import tinkersnook.ukvehiclechecker.data.local.ChecklistTickEntity
import tinkersnook.ukvehiclechecker.data.local.DateChoiceEntity
import tinkersnook.ukvehiclechecker.data.local.NoteEntity
import tinkersnook.ukvehiclechecker.data.local.ProviderEntity
import tinkersnook.ukvehiclechecker.data.local.ServiceRecordEntity
import tinkersnook.ukvehiclechecker.data.local.MotDefectEntity
import tinkersnook.ukvehiclechecker.data.local.MotTestEntity
import tinkersnook.ukvehiclechecker.data.local.RefreshJobEntity
import tinkersnook.ukvehiclechecker.data.local.ReminderSettingEntity
import tinkersnook.ukvehiclechecker.data.local.SourceRecordEntity
import tinkersnook.ukvehiclechecker.data.local.VehicleAttributeEntity
import tinkersnook.ukvehiclechecker.data.local.VehicleEntity
import tinkersnook.ukvehiclechecker.data.source.NotApplicableReason
import tinkersnook.ukvehiclechecker.data.source.DvlaJson
import tinkersnook.ukvehiclechecker.data.source.DvlaLookup
import tinkersnook.ukvehiclechecker.data.source.DvlaRecord
import tinkersnook.ukvehiclechecker.data.source.DvsaJson
import tinkersnook.ukvehiclechecker.data.source.SourceResult
import tinkersnook.ukvehiclechecker.data.source.UnavailableReason
import tinkersnook.ukvehiclechecker.data.source.VehicleDataSource
import tinkersnook.ukvehiclechecker.data.source.VehicleSourceRecord
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.combine

/** Vehicles saved while the app still had a sample source carry this source id prefix. They are tagged as sample data. */
private const val SAMPLE_PREFIX = "fixture"

sealed interface SearchOutcome {
    data class Saved(val vehicleId: String) : SearchOutcome
    data object InvalidInput : SearchOutcome
    data object NoRecord : SearchOutcome
    data class NotApplicable(val reason: NotApplicableReason) : SearchOutcome
    data class Unavailable(val reason: UnavailableReason) : SearchOutcome
    data class Failed(val code: String, val retryable: Boolean) : SearchOutcome
}

data class OverviewData(
    val vehicle: VehicleEntity,
    val attributes: Map<String, String>,
    val tests: List<MotTestEntity>,
    val checkedAt: Long?,
    val isSample: Boolean,
    val defects: List<MotDefectEntity> = emptyList(),
    val latestRefresh: RefreshJobEntity? = null,
    val mot: ResolvedDate = ResolvedDate.NONE,
    val tax: ResolvedDate = ResolvedDate.NONE,
    val serviceCount: Int = 0,
    val noteCount: Int = 0,
    val checklistDone: Int = 0,
    val patterns: List<DefectPattern> = emptyList(),
    val flags: List<MileageFlag> = emptyList(),
    /** Which source supplied the MOT expiry date, for the label on the overview. */
    val motSourceLabel: String? = null,
    /** The sources behind the stored facts, for example "DVLA and DVSA". */
    val sourceLabels: String = "",
)

data class DatesData(
    val registration: String?,
    val mot: ResolvedDate,
    val tax: ResolvedDate,
    val rows: List<ReminderSettingEntity>,
)

class VehicleRepository(
    private val db: AppDatabase,
    private val source: VehicleDataSource,
    private val reminders: ReminderHook = NoReminders,
    private val clock: Clock = Clock.systemUTC(),
    private val dvla: DvlaLookup? = null,
) {
    private val dao = db.vehicleDao()

    fun observeGarage(): Flow<List<GarageItem>> =
        combine(dao.observeVehicles(), dao.observeAllAttributes()) { vehicles, attributes ->
            val byVehicle = attributes.groupBy { it.vehicleId }
            vehicles.map { v ->
                val a = byVehicle[v.id].orEmpty()
                fun get(field: String) = a.firstOrNull { it.field == field && it.provenance == "SOURCE_VERIFIED" }?.value
                    ?: a.firstOrNull { it.field == field }?.value
                GarageItem(
                    id = v.id,
                    registration = v.registrationCurrent,
                    title = listOfNotNull(get("make"), get("model")).joinToString(" ").ifBlank { "Unknown vehicle" },
                    isOwned = v.isOwned,
                    addedAt = v.addedAt,
                    motExpiry = get("motExpiryDate"),
                    isSample = a.any { it.sourceId?.startsWith(SAMPLE_PREFIX) == true },
                )
            }
        }

    private val sharingScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val overviewFlows = ConcurrentHashMap<String, Flow<OverviewData?>>()

    /**
     * One shared flow per vehicle, kept for 30 seconds after the last screen leaves, so the vehicle's screens open
     * with the last result straight away and the database is queried once, not once per screen.
     */
    fun observeOverview(id: String): Flow<OverviewData?> = overviewFlows.getOrPut(id) {
        buildOverview(id).flowOn(Dispatchers.Default).shareIn(sharingScope, SharingStarted.WhileSubscribed(30_000), replay = 1)
    }

    private fun buildOverview(id: String): Flow<OverviewData?> {
        val base = combine(
            dao.observeVehicle(id),
            dao.observeAttributes(id),
            dao.observeMotTests(id),
            dao.observeSourceRecords(id),
            dao.observeChoices(id),
        ) { vehicle, attributes, tests, records, choices ->
            vehicle?.let {
                OverviewData(
                    vehicle = it,
                    attributes = attributes.filter { a -> a.provenance == "SOURCE_VERIFIED" }.associate { a -> a.field to a.value },
                    tests = tests,
                    checkedAt = records.firstOrNull()?.retrievedAt ?: attributes.mapNotNull { a -> a.verifiedAt }.maxOrNull(),
                    motSourceLabel = attributes.firstOrNull { a -> a.field == "motExpiryDate" && a.provenance == "SOURCE_VERIFIED" }?.sourceId?.let { id -> sourceLabelOf(id) },
                    sourceLabels = attributes.filter { a -> a.provenance == "SOURCE_VERIFIED" }.mapNotNull { a -> a.sourceId }.distinct().map { id -> sourceLabelOf(id) }.sorted().joinToString(" and "),
                    isSample = attributes.any { a -> a.sourceId?.startsWith(SAMPLE_PREFIX) == true },
                    mot = DateResolver.forType(DateType.MOT, attributes, choices),
                    tax = DateResolver.forType(DateType.TAX, attributes, choices),
                )
            }
        }
        val withDetail = combine(base, dao.observeDefects(id), dao.observeLatestRefresh(id)) { data, defects, refresh ->
            data?.copy(defects = defects, latestRefresh = refresh)
        }
        return combine(withDetail, dao.observeServiceCount(id), dao.observeNoteCount(id), dao.observeCheckedCount(id)) { data, services, notes, ticks ->
            data?.copy(
                serviceCount = services,
                noteCount = notes,
                checklistDone = ticks,
                patterns = HistoryPatterns.find(data.tests, data.defects),
                flags = MileageCheck.flags(data.tests),
            )
        }
    }

    fun observeDates(id: String): Flow<DatesData> =
        combine(dao.observeVehicle(id), dao.observeAttributes(id), dao.observeChoices(id), dao.observeReminderSettings(id)) { vehicle, attributes, choices, rows ->
            DatesData(
                registration = vehicle?.registrationCurrent,
                mot = DateResolver.forType(DateType.MOT, attributes, choices),
                tax = DateResolver.forType(DateType.TAX, attributes, choices),
                rows = rows,
            )
        }

    suspend fun registrationOf(id: String): String? = dao.getVehicle(id)?.registrationCurrent

    /** Sets or clears the date the user entered. A new date reopens any earlier choice. */
    suspend fun setUserDate(id: String, type: DateType, date: LocalDate?) {
        dao.deleteUserAttribute(id, type.field)
        dao.deleteChoice(id, type.name)
        if (date != null) {
            val now = clock.millis()
            dao.insertAttribute(
                VehicleAttributeEntity(
                    vehicleId = id, field = type.field, value = date.toString(), provenance = "USER_ENTERED",
                    sourceId = null, verifiedAt = null, createdAt = now,
                ),
            )
        }
        reminders.reschedule(id)
    }

    /** useSource removes the user's date. Otherwise the user's date is kept against the current source date. */
    suspend fun resolveConflict(id: String, type: DateType, useSource: Boolean) {
        if (useSource) {
            dao.deleteUserAttribute(id, type.field)
            dao.deleteChoice(id, type.name)
        } else {
            val source = dao.getAttributes(id).firstOrNull { it.field == type.field && it.provenance == "SOURCE_VERIFIED" }?.value
            if (source != null) dao.upsertChoice(DateChoiceEntity(id, type.name, source, "KEEP_MINE"))
        }
        reminders.reschedule(id)
    }

    /** Turning custom reminders on copies the current defaults into this vehicle. Turning them off deletes the copy. */
    suspend fun setCustomReminders(id: String, type: DateType, enabled: Boolean, defaults: List<ReminderSlot>) {
        if (enabled) {
            dao.upsertReminderSettings(
                defaults.mapIndexed { i, s ->
                    ReminderSettingEntity(vehicleId = id, type = type.name, slot = i + 1, enabled = s.enabled, offsetValue = s.value, offsetUnit = s.unit.name)
                },
            )
        } else {
            dao.deleteReminderSettings(id, type.name)
        }
        reminders.reschedule(id)
    }

    suspend fun updateReminderSlot(id: String, type: DateType, slot: Int, value: ReminderSlot) {
        dao.upsertReminderSettings(
            listOf(ReminderSettingEntity(vehicleId = id, type = type.name, slot = slot, enabled = value.enabled, offsetValue = value.value, offsetUnit = value.unit.name)),
        )
        reminders.reschedule(id)
    }

    fun observeProviders() = dao.observeProviders()

    /** Inserts the built-in list once, only when the table is empty. */
    suspend fun seedProviders(defaults: List<ProviderEntity>) {
        if (dao.providerCount() == 0) defaults.forEachIndexed { i, p -> dao.insertProvider(p.copy(id = 0, position = i)) }
    }

    suspend fun addProvider(name: String, url: String, note: String) {
        val position = (dao.maxProviderPosition() ?: -1) + 1
        dao.insertProvider(ProviderEntity(name = name.trim(), url = url, note = note.trim(), position = position))
    }

    suspend fun removeProvider(id: Long) = dao.deleteProvider(id)

    suspend fun saveProviderOrder(ids: List<Long>) {
        db.withTransaction { ids.forEachIndexed { index, id -> dao.setProviderPosition(id, index) } }
    }

    /** Puts back any built-in provider (matched by address) that is no longer in the list, at the end. */
    suspend fun restoreProviders(defaults: List<ProviderEntity>) {
        val present = dao.providerUrls().toSet()
        var position = (dao.maxProviderPosition() ?: -1) + 1
        defaults.filter { it.url !in present }.forEach { dao.insertProvider(it.copy(id = 0, position = position++)) }
    }

    fun observeTicks(id: String) = dao.observeTicks(id)
    suspend fun setTick(id: String, key: String, checked: Boolean) = dao.upsertTick(ChecklistTickEntity(id, key, checked))

    fun observeServiceRecords(id: String) = dao.observeServiceRecords(id)
    suspend fun saveServiceRecord(record: ServiceRecordEntity) = dao.upsertServiceRecord(record)
    suspend fun deleteServiceRecord(recordId: Long) = dao.deleteServiceRecord(recordId)

    fun observeNotes(id: String) = dao.observeNotes(id)
    suspend fun saveNote(note: NoteEntity) = dao.upsertNote(note)
    suspend fun deleteNote(noteId: Long) = dao.deleteNote(noteId)

    suspend fun setOwned(id: String, owned: Boolean) = dao.setOwned(id, owned, clock.millis())

    /** A failed or empty lookup never touches stored data: the last good result stays. */
    suspend fun search(raw: String): SearchOutcome {
        val registration = RegistrationNormaliser.normalise(raw) ?: return SearchOutcome.InvalidInput
        return lookupAndSave(registration)
    }

    /** Looks the vehicle up again and records the attempt. A failed attempt leaves the stored report as it was. */
    suspend fun refresh(id: String): SearchOutcome {
        val registration = dao.getVehicle(id)?.registrationCurrent ?: return SearchOutcome.NoRecord
        val started = clock.millis()
        val outcome = lookupAndSave(registration)
        val (status, code) = when (outcome) {
            is SearchOutcome.Saved -> "success" to null
            SearchOutcome.NoRecord -> "not_found" to null
            is SearchOutcome.NotApplicable -> "not_applicable" to outcome.reason.name
            is SearchOutcome.Unavailable -> "unavailable" to outcome.reason.name
            is SearchOutcome.Failed -> "failed" to outcome.code
            SearchOutcome.InvalidInput -> "failed" to "INVALID_INPUT"
        }
        dao.insertRefreshJob(
            RefreshJobEntity(
                vehicleId = id, sourceId = source.sourceId, startedAt = started,
                finishedAt = clock.millis(), status = status, errorCode = code,
            ),
        )
        return outcome
    }

    /** Removes the saved MOT history. The vehicle and its facts stay. */
    suspend fun deleteReport(id: String) = dao.deleteSourceRecordsFor(id)

    /** Removes the vehicle and everything stored against it. */
    suspend fun deleteVehicle(id: String) {
        reminders.cancel(id)
        overviewFlows.remove(id)
        dao.deleteVehicle(id)
    }

    suspend fun deleteAllReports() = dao.deleteAllSourceRecords()

    /**
     * Asks DVSA and, when a key is saved, DVLA at the same time. DVSA's record is saved first, then DVLA's facts are added
     * without overwriting anything DVSA supplied. With no DVSA details, a DVLA answer alone is enough to save the vehicle.
     */
    private suspend fun lookupAndSave(registration: String): SearchOutcome {
        val (dvsaResult, dvlaResult) = coroutineScope {
            val a = async { source.lookup(registration) }
            val b = dvla?.let { async { it.lookup(registration) } }
            a.await() to b?.await()
        }
        val dvlaOk = dvlaResult as? SourceResult.Success
        return when {
            dvsaResult is SourceResult.Success -> {
                val id = save(registration, dvsaResult.data, dvsaResult.checkedAt)
                if (dvlaOk != null) saveDvla(registration, dvlaOk.data, dvlaOk.checkedAt)
                reminders.reschedule(id)
                SearchOutcome.Saved(id)
            }
            dvlaOk != null -> {
                val id = saveDvla(registration, dvlaOk.data, dvlaOk.checkedAt)
                reminders.reschedule(id)
                SearchOutcome.Saved(id)
            }
            dvsaResult is SourceResult.Unavailable && dvsaResult.reason == UnavailableReason.NOT_CONFIGURED && dvlaResult != null -> notSaved(dvlaResult)
            else -> notSaved(dvsaResult)
        }
    }

    private fun notSaved(result: SourceResult<*>): SearchOutcome = when (result) {
        is SourceResult.NotFound -> SearchOutcome.NoRecord
        is SourceResult.NotApplicable -> SearchOutcome.NotApplicable(result.reason)
        is SourceResult.Unavailable -> SearchOutcome.Unavailable(result.reason)
        is SourceResult.Failure -> SearchOutcome.Failed(result.code, result.retryable)
        is SourceResult.Success -> SearchOutcome.Failed("UNEXPECTED", retryable = false)
    }

    private suspend fun save(registration: String, record: VehicleSourceRecord, checkedAt: Instant): String =
        db.withTransaction {
            val now = clock.millis()
            val existing = dao.findByRegistration(registration)
            val vehicleId = existing?.id ?: UUID.randomUUID().toString()
            dao.upsertVehicle(
                VehicleEntity(
                    id = vehicleId,
                    registrationCurrent = registration,
                    identityConfidence = "verified",
                    isOwned = existing?.isOwned ?: false,
                    addedAt = existing?.addedAt ?: now,
                    updatedAt = now,
                ),
            )
            dao.deleteAttributesFromSource(vehicleId, record.sourceId)
            dao.deleteSourceRecords(vehicleId, record.sourceId)

            // The latest expiry on any test; a vehicle with no test yet uses its first MOT due date.
            val latestExpiry = record.tests.mapNotNull { it.expiryDate }.maxOrNull() ?: record.motTestDueDate
            val pairs = listOf(
                "make" to record.make,
                "model" to record.model,
                "fuel" to record.fuel,
                "engineCc" to record.engineCc?.toString(),
                "firstRegistered" to record.firstRegistered?.toString(),
                "primaryColour" to record.primaryColour,
                "modelYear" to record.modelYear?.toString(),
                "outstandingRecallStatus" to record.outstandingRecall,
                "motExpiryDate" to latestExpiry?.toString(),
            )
            dao.insertAttributes(
                pairs.mapNotNull { (field, value) ->
                    value?.let {
                        VehicleAttributeEntity(
                            vehicleId = vehicleId, field = field, value = it,
                            provenance = "SOURCE_VERIFIED", sourceId = record.sourceId,
                            verifiedAt = checkedAt.toEpochMilli(), createdAt = now,
                        )
                    }
                },
            )
            // Anything DVLA stored for a field DVSA now supplies is dropped, so each fact has one source.
            dao.deleteAttributesFromSourceFields(vehicleId, DvlaJson.SOURCE_ID, pairs.filter { it.second != null }.map { it.first })
            val recordId = dao.insertSourceRecord(
                SourceRecordEntity(
                    vehicleId = vehicleId, sourceId = record.sourceId, category = "mot_history",
                    retrievedAt = checkedAt.toEpochMilli(), status = "success", statusReason = null,
                ),
            )
            val entities = record.tests.map {
                MotTestEntity(
                    vehicleId = vehicleId, sourceRecordId = recordId, testDate = it.testDate.toString(),
                    result = it.result, expiryDate = it.expiryDate?.toString(), mileage = it.odometer,
                    mileageUnit = it.unit, testId = it.testId,
                )
            }
            val ids = dao.insertMotTests(entities)
            val defects = record.tests.flatMapIndexed { index, test ->
                test.defects.map { MotDefectEntity(motTestId = ids[index], type = it.type, text = it.text, dangerous = it.dangerous) }
            }
            if (defects.isNotEmpty()) dao.insertMotDefects(defects)
            vehicleId
        }

    /**
     * Saves DVLA's facts. Tax and DVLA-only facts are always stored. Facts DVSA also supplies (make, fuel, engine, colour,
     * year, first registration, MOT expiry) are stored only when no other source has them, so a fact never has two sources.
     */
    private suspend fun saveDvla(registration: String, record: DvlaRecord, checkedAt: Instant): String =
        db.withTransaction {
            val now = clock.millis()
            val existing = dao.findByRegistration(registration)
            val vehicleId = existing?.id ?: UUID.randomUUID().toString()
            if (existing == null) {
                dao.upsertVehicle(
                    VehicleEntity(
                        id = vehicleId, registrationCurrent = registration, identityConfidence = "verified",
                        isOwned = false, addedAt = now, updatedAt = now,
                    ),
                )
            }
            dao.deleteAttributesFromSource(vehicleId, DvlaJson.SOURCE_ID)
            val others = dao.getAttributes(vehicleId).filter { it.provenance == "SOURCE_VERIFIED" }.map { it.field }.toSet()
            val shared = listOf(
                "make" to record.make,
                "fuel" to record.fuel,
                "engineCc" to record.engineCc?.toString(),
                "primaryColour" to record.colour,
                "modelYear" to record.yearOfManufacture?.toString(),
                "firstRegistered" to record.firstRegistered?.toString(),
                "motExpiryDate" to record.motExpiryDate?.toString(),
            ).filter { (field, _) -> field !in others }
            val own = listOf(
                "taxStatus" to record.taxStatus,
                "taxDueDate" to record.taxDueDate?.toString(),
                "motStatus" to record.motStatus,
                "co2Emissions" to record.co2Emissions?.toString(),
                "markedForExport" to record.markedForExport?.toString(),
                "dateOfLastV5CIssued" to record.lastV5cIssued?.toString(),
            )
            dao.insertAttributes(
                (shared + own).mapNotNull { (field, value) ->
                    value?.let {
                        VehicleAttributeEntity(
                            vehicleId = vehicleId, field = field, value = it, provenance = "SOURCE_VERIFIED",
                            sourceId = DvlaJson.SOURCE_ID, verifiedAt = checkedAt.toEpochMilli(), createdAt = now,
                        )
                    }
                },
            )
            vehicleId
        }
}

private fun sourceLabelOf(sourceId: String): String = when (sourceId) {
    DvsaJson.SOURCE_ID -> "DVSA"
    DvlaJson.SOURCE_ID -> "DVLA"
    else -> sourceId
}
