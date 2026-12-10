package tinkersnook.ukvehiclechecker.ui

import tinkersnook.ukvehiclechecker.ui.theme.LocalWarningColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import tinkersnook.ukvehiclechecker.data.local.NoteEntity
import tinkersnook.ukvehiclechecker.data.local.ServiceRecordEntity
import tinkersnook.ukvehiclechecker.domain.Money
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import java.time.LocalDate
import java.util.Locale

@Composable
fun OwnershipScreen(id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: OwnershipViewModel = viewModel(key = "own-$id", factory = OwnershipViewModel.factory(context.container, id))
    val data by vm.data.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    var editingRecord by remember { mutableStateOf<ServiceRecordEntity?>(null) }
    var addingRecord by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var addingNote by remember { mutableStateOf(false) }
    var deleteRecord by remember { mutableStateOf<ServiceRecordEntity?>(null) }
    var deleteNote by remember { mutableStateOf<NoteEntity?>(null) }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val d = data
        if (d == null) {
            if (loaded) Text("Vehicle not found.") else LoadingBox()
            return@Column
        }
        Text("Ownership", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(d.vehicle.registrationCurrent?.let { RegistrationNormaliser.format(it) } ?: "")

        val latest = d.tests.firstOrNull()
        val advisories = latest?.let { t -> d.defects.filter { it.motTestId == t.id && !it.type.equals("FAIL", true) } }.orEmpty()
        Text("MOT Advisories", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        InfoCard {
            if (latest == null) Text("No MOT test is stored yet.")
            else if (advisories.isEmpty()) Text("The latest MOT, on ${formatDate(latest.testDate)}, listed none.")
            else {
                Text("From the MOT on ${formatDate(latest.testDate)}:", style = MaterialTheme.typography.bodySmall)
                advisories.forEachIndexed { index, defect ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(defect.type.lowercase().replaceFirstChar { c -> c.uppercase() } + ": ")
                            }
                            append(defect.text)
                        },
                    )
                }
            }
        }

        Text("Service records", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Button(onClick = { addingRecord = true }, modifier = Modifier.fillMaxWidth()) { Text("Add a service record") }
        if (records.isEmpty()) Text("Nothing recorded yet. Records stay on this phone and are marked as entered by you.", style = MaterialTheme.typography.bodySmall)
        records.forEach { r ->
            InfoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatDate(r.date), fontWeight = FontWeight.SemiBold)
                    r.costMinor?.let { Text(Money.format(it)) }
                }
                Text(r.description)
                r.odometer?.let { Text("${String.format(Locale.UK, "%,d", it)} miles or km as entered", style = MaterialTheme.typography.bodySmall) }
                Row {
                    TextButton(onClick = { editingRecord = r }) { Text("Edit") }
                    TextButton(onClick = { deleteRecord = r }) { Text("Delete", color = LocalWarningColors.current.accent) }
                }
            }
        }

        Text("Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Button(onClick = { addingNote = true }, modifier = Modifier.fillMaxWidth()) { Text("Add a note") }
        if (notes.isEmpty()) Text("No notes yet.", style = MaterialTheme.typography.bodySmall)
        notes.forEach { n ->
            InfoCard {
                Text(n.body)
                Text("Updated ${formatDateTime(n.updatedAt)}", style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(onClick = { editingNote = n }) { Text("Edit") }
                    TextButton(onClick = { deleteNote = n }) { Text("Delete", color = LocalWarningColors.current.accent) }
                }
            }
        }
    }

    if (addingRecord || editingRecord != null) {
        ServiceDialog(
            initial = editingRecord,
            vehicleId = id,
            onSave = { vm.saveRecord(it); addingRecord = false; editingRecord = null },
            onDismiss = { addingRecord = false; editingRecord = null },
        )
    }
    if (addingNote || editingNote != null) {
        NoteDialog(
            initial = editingNote,
            vehicleId = id,
            onSave = { vm.saveNote(it); addingNote = false; editingNote = null },
            onDismiss = { addingNote = false; editingNote = null },
        )
    }
    deleteRecord?.let { r ->
        ConfirmDelete("Delete this service record?", { vm.deleteRecord(r.id); deleteRecord = null }, { deleteRecord = null })
    }
    deleteNote?.let { n ->
        ConfirmDelete("Delete this note?", { vm.deleteNote(n.id); deleteNote = null }, { deleteNote = null })
    }
}

@Composable
private fun ConfirmDelete(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete", color = LocalWarningColors.current.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ServiceDialog(initial: ServiceRecordEntity?, vehicleId: String, onSave: (ServiceRecordEntity) -> Unit, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(initial?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()) }
    var pickDate by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var mileage by remember { mutableStateOf(initial?.odometer?.toString().orEmpty()) }
    var cost by remember { mutableStateOf(initial?.costMinor?.let { String.format(Locale.UK, "%.2f", it / 100.0) }.orEmpty()) }
    val costMinor = Money.parseMinor(cost)
    val costOk = cost.isBlank() || costMinor != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add a service record" else "Edit service record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDate = true }) { Text(formatDate(date.toString())) }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("What was done") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = mileage,
                    onValueChange = { mileage = it.filter { c -> c.isDigit() }.take(7) },
                    label = { Text("Mileage (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it },
                    label = { Text("Cost in pounds (optional)") },
                    singleLine = true,
                    isError = !costOk,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = description.isNotBlank() && costOk,
                onClick = {
                    onSave(
                        ServiceRecordEntity(
                            id = initial?.id ?: 0, vehicleId = vehicleId, date = date.toString(),
                            odometer = mileage.toIntOrNull(), description = description.trim(),
                            costMinor = if (cost.isBlank()) null else costMinor,
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (pickDate) DatePickDialog(initial = date, onSave = { date = it; pickDate = false }, onDismiss = { pickDate = false })
}

@Composable
private fun NoteDialog(initial: NoteEntity?, vehicleId: String, onSave: (NoteEntity) -> Unit, onDismiss: () -> Unit) {
    var body by remember { mutableStateOf(initial?.body.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add a note" else "Edit note") },
        text = { OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth()) },
        confirmButton = {
            TextButton(
                enabled = body.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(NoteEntity(id = initial?.id ?: 0, vehicleId = vehicleId, body = body.trim(), createdAt = initial?.createdAt ?: now, updatedAt = now))
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
