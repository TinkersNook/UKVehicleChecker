package tinkersnook.ukvehiclechecker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VehicleEntity::class, VehicleAttributeEntity::class, SourceRecordEntity::class, MotTestEntity::class,
        MotDefectEntity::class, RefreshJobEntity::class, ReminderSettingEntity::class, DateChoiceEntity::class,
        ChecklistTickEntity::class, ServiceRecordEntity::class, NoteEntity::class, ProviderEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vehicleDao(): VehicleDao

    companion object {
        /** Adds MOT defects and refresh jobs. Unverified: written by hand without a compiler or device run. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mot_defect` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`motTestId` INTEGER NOT NULL, `type` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                        "`dangerous` INTEGER NOT NULL, FOREIGN KEY(`motTestId`) REFERENCES `mot_test`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mot_defect_motTestId` ON `mot_defect` (`motTestId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `refresh_job` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`vehicleId` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, " +
                        "`finishedAt` INTEGER, `status` TEXT NOT NULL, `errorCode` TEXT, " +
                        "FOREIGN KEY(`vehicleId`) REFERENCES `vehicle`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_refresh_job_vehicleId` ON `refresh_job` (`vehicleId`)")
            }
        }

        /** Adds per-vehicle reminder settings and date choices. Unverified: written by hand without a compiler or device run. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reminder_setting` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`vehicleId` TEXT NOT NULL, `type` TEXT NOT NULL, `slot` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, " +
                        "`offsetValue` INTEGER NOT NULL, `offsetUnit` TEXT NOT NULL, FOREIGN KEY(`vehicleId`) " +
                        "REFERENCES `vehicle`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_setting_vehicleId` ON `reminder_setting` (`vehicleId`)")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_reminder_setting_vehicleId_type_slot` " +
                        "ON `reminder_setting` (`vehicleId`, `type`, `slot`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `date_choice` (`vehicleId` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                        "`sourceValue` TEXT NOT NULL, `choice` TEXT NOT NULL, PRIMARY KEY(`vehicleId`, `type`), " +
                        "FOREIGN KEY(`vehicleId`) REFERENCES `vehicle`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }

        /** Adds checklist ticks, service records and notes. Unverified: written by hand without a compiler or device run. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `checklist_tick` (`vehicleId` TEXT NOT NULL, `itemKey` TEXT NOT NULL, " +
                        "`checked` INTEGER NOT NULL, PRIMARY KEY(`vehicleId`, `itemKey`), FOREIGN KEY(`vehicleId`) " +
                        "REFERENCES `vehicle`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `service_record` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`vehicleId` TEXT NOT NULL, `date` TEXT NOT NULL, `odometer` INTEGER, `description` TEXT NOT NULL, " +
                        "`costMinor` INTEGER, FOREIGN KEY(`vehicleId`) REFERENCES `vehicle`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_record_vehicleId` ON `service_record` (`vehicleId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `note` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`vehicleId` TEXT NOT NULL, `body` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, FOREIGN KEY(`vehicleId`) REFERENCES `vehicle`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_vehicleId` ON `note` (`vehicleId`)")
            }
        }

        /** Adds the provider list. Unverified: written by hand without a compiler or device run. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `provider` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `url` TEXT NOT NULL, `note` TEXT NOT NULL, `position` INTEGER NOT NULL)",
                )
            }
        }
    }
}
