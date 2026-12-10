package tinkersnook.ukvehiclechecker

import android.content.Context
import androidx.room.Room
import tinkersnook.ukvehiclechecker.data.credentials.CredentialStore
import tinkersnook.ukvehiclechecker.data.credentials.DvlaKeyStore
import tinkersnook.ukvehiclechecker.data.credentials.DvsaTokenClient
import tinkersnook.ukvehiclechecker.data.local.AppDatabase
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.data.source.DvlaVehicleSource
import tinkersnook.ukvehiclechecker.data.source.DvsaVehicleSource
import tinkersnook.ukvehiclechecker.data.source.SwitchingDvlaSource
import tinkersnook.ukvehiclechecker.data.vision.ScanBridge
import tinkersnook.ukvehiclechecker.data.source.SwitchingVehicleSource
import tinkersnook.ukvehiclechecker.domain.VehicleRepository
import tinkersnook.ukvehiclechecker.reminders.KeyReminderScheduler
import tinkersnook.ukvehiclechecker.reminders.ReminderScheduler

/** Manual dependency wiring. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val db = Room.databaseBuilder(appContext, AppDatabase::class.java, "vehicle-checker.db")
        .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
        .build()
    val settings = SettingsStore(appContext)
    val credentials = CredentialStore(appContext)
    val dvsaTokens = DvsaTokenClient()
    val dvlaKeys = DvlaKeyStore(appContext)
    val keyReminders = KeyReminderScheduler(appContext, settings)
    val scanBridge = ScanBridge()
    val reminders = ReminderScheduler(appContext, db.vehicleDao(), settings)
    val repository = VehicleRepository(
        db,
        SwitchingVehicleSource(settings, DvsaVehicleSource(credentials, dvsaTokens), keyReminders),
        reminders,
        dvla = SwitchingDvlaSource(settings, DvlaVehicleSource(dvlaKeys)),
    )
}
