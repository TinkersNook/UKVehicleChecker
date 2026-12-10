package tinkersnook.ukvehiclechecker.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.domain.DeliveryTime
import tinkersnook.ukvehiclechecker.domain.RepeatUnit

private val timePattern = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

/** The default reminders card: offsets, repeat, delivery time and alert status. Sits inside the Settings screen. */
@Composable
fun ReminderSections() {
    val context = LocalContext.current
    val vm: RemindersViewModel = viewModel(factory = RemindersViewModel.factory(context.container))
    val settings by vm.settings.collectAsStateWithLifecycle()
    val r = settings.reminders
    var timeText by remember(r.delivery) { mutableStateOf(String.format("%02d:%02d", r.delivery.hour, r.delivery.minute)) }
    var alertsOn by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) alertsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    InfoCard {
        Text("Default reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Used for your keys, and as the start point for MOT and tax.", style = MaterialTheme.typography.bodySmall)
        r.slots.forEachIndexed { i, slot -> SlotRow(slot, onChange = { vm.setSlot(i, it) }) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Checkbox(checked = r.repeat.enabled, onCheckedChange = { vm.setRepeat(r.repeat.copy(enabled = it)) })
            Text("Repeat every")
            NumberField(r.repeat.interval, if (r.repeat.unit == RepeatUnit.HOURS) 72 else 30, { vm.setRepeat(r.repeat.copy(interval = it)) })
            UnitPicker(r.repeat.unit.label(r.repeat.interval), RepeatUnit.entries.map { it.label(r.repeat.interval) to it }) {
                vm.setRepeat(r.repeat.copy(unit = it))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Up to")
            NumberField(r.repeat.maxRepeats, 10, { vm.setRepeat(r.repeat.copy(maxRepeats = it)) }, Modifier.width(72.dp))
            Text("times, until I open it, mark it done or swipe it away", style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Delivery time")
            OutlinedTextField(
                value = timeText,
                onValueChange = { t ->
                    timeText = t
                    if (timePattern.matches(t)) vm.setDelivery(DeliveryTime(t.substring(0, 2).toInt(), t.substring(3, 5).toInt()))
                },
                singleLine = true,
                isError = !timePattern.matches(timeText),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(110.dp),
            )
        }
        Text(
            if (alertsOn) "Alerts allowed. Battery settings may delay delivery." else "Alerts are off. Reminders stay saved but you will not see them.",
            style = MaterialTheme.typography.bodySmall,
        )
        if (!alertsOn) {
            OutlinedButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }) { Text("Open notification settings") }
        }
    }
}
