package tinkersnook.ukvehiclechecker.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.domain.DateSource
import tinkersnook.ukvehiclechecker.domain.DateType
import tinkersnook.ukvehiclechecker.domain.PlanState
import tinkersnook.ukvehiclechecker.domain.PlannedReminder
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import tinkersnook.ukvehiclechecker.domain.ReminderLogic
import tinkersnook.ukvehiclechecker.domain.ReminderPlanner
import tinkersnook.ukvehiclechecker.domain.ReminderSlot
import tinkersnook.ukvehiclechecker.domain.ResolvedDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

private fun DateType.title() = if (this == DateType.MOT) "MOT expiry" else "Tax due"
private fun DateType.plural() = if (this == DateType.MOT) "MOT expiry dates" else "tax due dates"
private fun DateType.sourceName() = if (this == DateType.MOT) "DVSA" else "DVLA"

/** The source that actually supplied the date: MOT expiry can come from DVLA when there are no DVSA details. */
private fun ResolvedDate.sourceNameOr(type: DateType) = sourceLabel ?: type.sourceName()

private fun needsNotificationPrompt(context: Context, promptShown: Boolean): Boolean =
    Build.VERSION.SDK_INT >= 33 && !promptShown &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

@Composable
fun DatesScreen(id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: DatesViewModel = viewModel(key = "dates-$id", factory = DatesViewModel.factory(context.container, id))
    val ui by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<DateType?>(null) }
    var askNotifications by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val s = ui
    if (s == null) {
        Text("Loading...", modifier = Modifier.padding(16.dp))
        return
    }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Reminders and dates", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(s.dates.registration?.let { RegistrationNormaliser.format(it) } ?: "")
        DateType.entries.forEach { type -> DateCard(type, s, vm, onSetDate = { editing = type }) }
        Text(
            "Reminders are a convenience. Android may delay them, and they do not show whether the car is legally taxed or tested.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    editing?.let { type ->
        val resolved = s.resolved(type)
        DatePickDialog(
            initial = resolved.userDate ?: resolved.date,
            onSave = { date ->
                editing = null
                vm.setDate(type, date)
                if (needsNotificationPrompt(context, s.promptShown)) askNotifications = true
            },
            onDismiss = { editing = null },
        )
    }
    if (askNotifications) {
        AlertDialog(
            onDismissRequest = { askNotifications = false },
            title = { Text("Allow notifications?") },
            text = { Text("Allow notifications so reminders can reach you. Android will ask next. If you say no, your reminders stay saved and Settings shows alerts are off.") },
            confirmButton = {
                TextButton(onClick = {
                    askNotifications = false
                    vm.markPrompted()
                    if (Build.VERSION.SDK_INT >= 33) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { askNotifications = false; vm.markPrompted() }) { Text("Not now") } },
        )
    }
}

@Composable
private fun DateCard(type: DateType, ui: DatesUi, vm: DatesViewModel, onSetDate: () -> Unit) {
    val resolved = ui.resolved(type)
    val custom = ui.dates.rows.any { it.type == type.name }
    val slots = ReminderLogic.effectiveSlots(ui.dates.rows, type, ui.defaults)
    var showConflict by remember(resolved.conflict, resolved.sourceDate, resolved.userDate) { mutableStateOf(resolved.conflict) }

    InfoCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(type.title(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(resolved.date?.let { formatDate(it.toString()) } ?: if (resolved.conflict) "Two dates" else "Not set")
        }
        Text(sourceLine(type, resolved), style = MaterialTheme.typography.bodySmall)
        Row {
            TextButton(onClick = onSetDate) { Text(if (resolved.userDate != null) "Change date" else "Set date") }
            if (resolved.userDate != null) TextButton(onClick = { vm.setDate(type, null) }) { Text("Remove my date") }
        }
        if (resolved.conflict) {
            Text("Two different dates. Choose which is right.", color = MaterialTheme.colorScheme.error)
            Button(onClick = { showConflict = true }) { Text("Choose") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Custom reminders")
            Switch(checked = custom, enabled = resolved.date != null, onCheckedChange = { vm.setCustom(type, it) })
        }
        val due = resolved.date
        if (due == null) {
            Text("Set a date first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val plan = ReminderPlanner.plan(due, slots, ui.defaults.delivery, ZoneId.systemDefault(), ZonedDateTime.now())
            if (!custom) {
                Text("Off: uses ${if (resolved.source == DateSource.SOURCE) resolved.sourceNameOr(type) else "your"} date with your default reminders.", style = MaterialTheme.typography.bodySmall)
                slots.forEachIndexed { i, slot -> planNote(plan.firstOrNull { it.slot == i + 1 }, slot)?.let { Text(it, style = MaterialTheme.typography.bodySmall) } }
            } else {
                slots.forEachIndexed { i, slot ->
                    SlotRow(slot, onChange = { vm.setSlot(type, i + 1, it) }, note = planNote(plan.firstOrNull { it.slot == i + 1 }, slot))
                }
            }
        }
    }
    if (showConflict && resolved.conflict) {
        AlertDialog(
            onDismissRequest = { showConflict = false },
            title = { Text("Two ${type.plural()}") },
            text = { Text("${resolved.sourceNameOr(type)} shows ${formatDate(resolved.sourceDate?.toString())}. You entered ${formatDate(resolved.userDate?.toString())}.") },
            confirmButton = { TextButton(onClick = { showConflict = false; vm.resolve(type, true) }) { Text("Use ${resolved.sourceNameOr(type)}'s date") } },
            dismissButton = { TextButton(onClick = { showConflict = false; vm.resolve(type, false) }) { Text("Keep mine") } },
        )
    }
}

private fun sourceLine(type: DateType, r: ResolvedDate): String = when {
    r.conflict -> "${r.sourceNameOr(type)} and your own date differ."
    r.source == DateSource.SOURCE -> "From ${r.sourceNameOr(type)}."
    r.source == DateSource.USER -> "Entered by you."
    else -> "No date yet."
}

private fun planNote(p: PlannedReminder?, slot: ReminderSlot): String? {
    if (!slot.enabled) return "Off."
    p ?: return null
    val whenText = formatDate(p.fireAt.toLocalDate().toString()) + String.format(", %02d:%02d", p.fireAt.hour, p.fireAt.minute)
    return when (p.state) {
        PlanState.PENDING -> "$whenText (${slot.value} ${slot.unit.label(slot.value)} before)."
        PlanState.SKIPPED_PAST -> "$whenText. Skipped: that time has passed."
        PlanState.MERGED -> "$whenText. Merged with another reminder at the same time."
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickDialog(initial: LocalDate?, onSave: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = { state.selectedDateMillis?.let { onSave(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state = state) }
}
