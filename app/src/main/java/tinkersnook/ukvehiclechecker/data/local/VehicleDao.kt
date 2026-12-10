package tinkersnook.ukvehiclechecker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicle")
    fun observeVehicles(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicle WHERE id = :id")
    fun observeVehicle(id: String): Flow<VehicleEntity?>

    @Query("SELECT * FROM vehicle WHERE registrationCurrent = :registration LIMIT 1")
    suspend fun findByRegistration(registration: String): VehicleEntity?

    // @Upsert updates in place. REPLACE would delete the row and cascade-delete its children.
    @Upsert
    suspend fun upsertVehicle(vehicle: VehicleEntity)

    @Query("UPDATE vehicle SET isOwned = :owned, updatedAt = :now WHERE id = :id")
    suspend fun setOwned(id: String, owned: Boolean, now: Long)

    @Query("SELECT * FROM vehicle_attribute")
    fun observeAllAttributes(): Flow<List<VehicleAttributeEntity>>

    @Query("SELECT * FROM vehicle_attribute WHERE vehicleId = :id")
    fun observeAttributes(id: String): Flow<List<VehicleAttributeEntity>>

    @Query("DELETE FROM vehicle_attribute WHERE vehicleId = :id AND sourceId = :sourceId")
    suspend fun deleteAttributesFromSource(id: String, sourceId: String)

    @Query("DELETE FROM vehicle_attribute WHERE vehicleId = :id AND sourceId = :sourceId AND field IN (:fields)")
    suspend fun deleteAttributesFromSourceFields(id: String, sourceId: String, fields: List<String>)

    @Insert
    suspend fun insertAttributes(attributes: List<VehicleAttributeEntity>)

    @Query("DELETE FROM source_record WHERE vehicleId = :id AND sourceId = :sourceId")
    suspend fun deleteSourceRecords(id: String, sourceId: String)

    @Insert
    suspend fun insertSourceRecord(record: SourceRecordEntity): Long

    @Query("SELECT * FROM source_record WHERE vehicleId = :id ORDER BY retrievedAt DESC")
    fun observeSourceRecords(id: String): Flow<List<SourceRecordEntity>>

    @Insert
    suspend fun insertMotTests(tests: List<MotTestEntity>): List<Long>

    @Insert
    suspend fun insertMotDefects(defects: List<MotDefectEntity>)

    @Query("SELECT d.* FROM mot_defect d INNER JOIN mot_test t ON d.motTestId = t.id WHERE t.vehicleId = :id")
    fun observeDefects(id: String): Flow<List<MotDefectEntity>>

    @Insert
    suspend fun insertRefreshJob(job: RefreshJobEntity)

    @Query("SELECT * FROM refresh_job WHERE vehicleId = :id ORDER BY startedAt DESC LIMIT 1")
    fun observeLatestRefresh(id: String): Flow<RefreshJobEntity?>

    @Query("SELECT * FROM vehicle WHERE id = :id")
    suspend fun getVehicle(id: String): VehicleEntity?

    /** Deleting a vehicle cascades to its attributes, source records, MOT tests, defects and refresh jobs. */
    @Query("DELETE FROM vehicle WHERE id = :id")
    suspend fun deleteVehicle(id: String)

    /** Deleting source records cascades to MOT tests and defects. The vehicle and its attributes stay. */
    @Query("DELETE FROM source_record WHERE vehicleId = :id")
    suspend fun deleteSourceRecordsFor(id: String)

    @Query("DELETE FROM source_record")
    suspend fun deleteAllSourceRecords()

    @Query("SELECT * FROM mot_test WHERE vehicleId = :id ORDER BY testDate DESC")
    fun observeMotTests(id: String): Flow<List<MotTestEntity>>

    @Query("SELECT id FROM vehicle")
    suspend fun getAllVehicleIds(): List<String>

    @Query("SELECT * FROM vehicle_attribute WHERE vehicleId = :id")
    suspend fun getAttributes(id: String): List<VehicleAttributeEntity>

    @Insert
    suspend fun insertAttribute(attribute: VehicleAttributeEntity)

    @Query("DELETE FROM vehicle_attribute WHERE vehicleId = :id AND field = :field AND provenance = 'USER_ENTERED'")
    suspend fun deleteUserAttribute(id: String, field: String)

    @Query("SELECT * FROM reminder_setting WHERE vehicleId = :id")
    fun observeReminderSettings(id: String): Flow<List<ReminderSettingEntity>>

    @Query("SELECT * FROM reminder_setting WHERE vehicleId = :id")
    suspend fun getReminderSettings(id: String): List<ReminderSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminderSettings(rows: List<ReminderSettingEntity>)

    @Query("DELETE FROM reminder_setting WHERE vehicleId = :id AND type = :type")
    suspend fun deleteReminderSettings(id: String, type: String)

    @Query("SELECT * FROM date_choice WHERE vehicleId = :id")
    fun observeChoices(id: String): Flow<List<DateChoiceEntity>>

    @Query("SELECT * FROM date_choice WHERE vehicleId = :id")
    suspend fun getChoices(id: String): List<DateChoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChoice(choice: DateChoiceEntity)

    @Query("DELETE FROM date_choice WHERE vehicleId = :id AND type = :type")
    suspend fun deleteChoice(id: String, type: String)

    @Query("SELECT * FROM checklist_tick WHERE vehicleId = :id")
    fun observeTicks(id: String): Flow<List<ChecklistTickEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTick(tick: ChecklistTickEntity)

    @Query("SELECT COUNT(*) FROM checklist_tick WHERE vehicleId = :id AND checked = 1")
    fun observeCheckedCount(id: String): Flow<Int>

    @Query("SELECT * FROM service_record WHERE vehicleId = :id ORDER BY `date` DESC, id DESC")
    fun observeServiceRecords(id: String): Flow<List<ServiceRecordEntity>>

    @Upsert
    suspend fun upsertServiceRecord(record: ServiceRecordEntity)

    @Query("DELETE FROM service_record WHERE id = :recordId")
    suspend fun deleteServiceRecord(recordId: Long)

    @Query("SELECT COUNT(*) FROM service_record WHERE vehicleId = :id")
    fun observeServiceCount(id: String): Flow<Int>

    @Query("SELECT * FROM note WHERE vehicleId = :id ORDER BY updatedAt DESC")
    fun observeNotes(id: String): Flow<List<NoteEntity>>

    @Upsert
    suspend fun upsertNote(note: NoteEntity)

    @Query("DELETE FROM note WHERE id = :noteId")
    suspend fun deleteNote(noteId: Long)

    @Query("SELECT COUNT(*) FROM note WHERE vehicleId = :id")
    fun observeNoteCount(id: String): Flow<Int>

    @Query("SELECT * FROM provider ORDER BY position, id")
    fun observeProviders(): Flow<List<ProviderEntity>>

    @Insert
    suspend fun insertProvider(provider: ProviderEntity): Long

    @Query("DELETE FROM provider WHERE id = :id")
    suspend fun deleteProvider(id: Long)

    @Query("UPDATE provider SET position = :position WHERE id = :id")
    suspend fun setProviderPosition(id: Long, position: Int)

    @Query("SELECT COUNT(*) FROM provider")
    suspend fun providerCount(): Int

    @Query("SELECT MAX(position) FROM provider")
    suspend fun maxProviderPosition(): Int?

    @Query("SELECT url FROM provider")
    suspend fun providerUrls(): List<String>
}
