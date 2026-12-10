package tinkersnook.ukvehiclechecker.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "vehicle")
data class VehicleEntity(
    @PrimaryKey val id: String,
    val registrationCurrent: String?,
    val identityConfidence: String,
    val isOwned: Boolean,
    val addedAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "vehicle_attribute",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class VehicleAttributeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val field: String,
    val value: String,
    val provenance: String,
    val sourceId: String?,
    val verifiedAt: Long?,
    val createdAt: Long,
)

@Entity(
    tableName = "source_record",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class SourceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val sourceId: String,
    val category: String,
    val retrievedAt: Long,
    val status: String,
    val statusReason: String?,
)

@Entity(
    tableName = "mot_test",
    foreignKeys = [
        ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(SourceRecordEntity::class, ["id"], ["sourceRecordId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("vehicleId"), Index("sourceRecordId"), Index(value = ["vehicleId", "testId"], unique = true)],
)
data class MotTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val sourceRecordId: Long,
    val testDate: String,
    val result: String,
    val expiryDate: String?,
    val mileage: Int?,
    val mileageUnit: String?,
    val testId: String?,
)

@Entity(
    tableName = "mot_defect",
    foreignKeys = [ForeignKey(MotTestEntity::class, ["id"], ["motTestId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("motTestId")],
)
data class MotDefectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val motTestId: Long,
    val type: String,
    val text: String,
    val dangerous: Boolean,
)

@Entity(
    tableName = "refresh_job",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class RefreshJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val sourceId: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val status: String,
    val errorCode: String?,
)

@Entity(
    tableName = "reminder_setting",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId"), Index(value = ["vehicleId", "type", "slot"], unique = true)],
)
data class ReminderSettingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val type: String,
    val slot: Int,
    val enabled: Boolean,
    val offsetValue: Int,
    val offsetUnit: String,
)

/** Records that the user kept their own date against a specific source date. A different source date reopens the conflict. */
@Entity(
    tableName = "date_choice",
    primaryKeys = ["vehicleId", "type"],
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
)
data class DateChoiceEntity(
    val vehicleId: String,
    val type: String,
    val sourceValue: String,
    val choice: String,
)

@Entity(
    tableName = "checklist_tick",
    primaryKeys = ["vehicleId", "itemKey"],
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
)
data class ChecklistTickEntity(val vehicleId: String, val itemKey: String, val checked: Boolean)

@Entity(
    tableName = "service_record",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class ServiceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val date: String,
    val odometer: Int?,
    val description: String,
    /** Pence, so there is no floating-point money. */
    val costMinor: Long?,
)

@Entity(
    tableName = "note",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val body: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Paid check providers: global, not tied to a vehicle. Seeded once from the built-in list, then edited by the user. */
@Entity(tableName = "provider")
data class ProviderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val note: String,
    val position: Int,
)
