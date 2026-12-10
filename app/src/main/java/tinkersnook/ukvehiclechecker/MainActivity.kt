package tinkersnook.ukvehiclechecker

import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tinkersnook.ukvehiclechecker.data.prefs.AppSettings
import tinkersnook.ukvehiclechecker.reminders.Notifications
import tinkersnook.ukvehiclechecker.reminders.ReminderScheduler
import tinkersnook.ukvehiclechecker.ui.AppNav
import tinkersnook.ukvehiclechecker.ui.theme.AppTheme

/** FragmentActivity because the fingerprint/PIN prompt needs one. */
class MainActivity : FragmentActivity() {
    private val startVehicle = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val settings by (application as App).container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            AppTheme(appearance = settings.appearance, customMain = settings.customMain, customAlert = settings.customAlert) {
                AppNav(startVehicleId = startVehicle.value, onStartHandled = { startVehicle.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** Opening a reminder counts as answering it: its pending repeats are cancelled. */
    private fun handle(intent: Intent?) {
        intent?.getStringExtra(Notifications.EXTRA_ANSWER_KEY)?.let { ReminderScheduler.cancelRepeats(this, it) }
        intent?.getStringExtra(Notifications.EXTRA_VEHICLE_ID)?.let { startVehicle.value = it }
        intent?.removeExtra(Notifications.EXTRA_ANSWER_KEY)
        intent?.removeExtra(Notifications.EXTRA_VEHICLE_ID)
    }
}
