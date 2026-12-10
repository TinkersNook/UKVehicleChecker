package tinkersnook.ukvehiclechecker.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.data.vision.PlateReader
import tinkersnook.ukvehiclechecker.data.vision.ScanOutcome
import tinkersnook.ukvehiclechecker.domain.GarageFilter
import tinkersnook.ukvehiclechecker.domain.GarageItem
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser

@Composable
fun HomeScreen(onOpenVehicle: (String) -> Unit, onOpenDvsa: () -> Unit, onOpenScan: () -> Unit, onOpenDvla: () -> Unit) {
    val context = LocalContext.current
    val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(context.container))
    val settings by vm.settings.collectAsStateWithLifecycle()
    val setup by vm.setup.collectAsStateWithLifecycle()
    val garage by vm.garage.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    var registration by rememberSaveable { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var reading by remember { mutableStateOf(false) }
    var photoMessage by remember { mutableStateOf<String?>(null) }
    val bridge = context.container.scanBridge
    val scanned by bridge.pending.collectAsStateWithLifecycle()
    LaunchedEffect(scanned) {
        scanned?.let { result ->
            result.text?.let { registration = it }
            photoMessage = result.message
            bridge.pending.value = null
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                reading = true
                photoMessage = "Reading the photo..."
                val result = ScanOutcome.from(PlateReader.read(context, uri))
                result.text?.let { registration = it }
                photoMessage = result.message
                reading = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("UK Vehicle Checker", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        val saved = settings
        val items = garage
        val bothUnset = saved != null && saved.dvsaStatus == "NOT_SET" && saved.dvlaStatus == "NOT_SET"
        val bothSet = saved != null && saved.dvsaStatus != "NOT_SET" && saved.dvlaStatus != "NOT_SET"
        // The welcome screen stays until both services are set, or until "Continue to search" once one is.
        LaunchedEffect(bothUnset, bothSet) {
            if (bothUnset) vm.setSetup(true) else if (bothSet) vm.setSetup(false)
        }
        val showWelcome = bothUnset || (setup && !bothSet)
        if (saved == null) {
            // Saved settings are still loading: show nothing rather than the sign-up screen.
        } else if (showWelcome) {
            Welcome(context, saved.dvsaStatus, saved.dvlaStatus, onOpenDvsa, onOpenDvla, onContinue = if (bothUnset) null else ({ vm.setSetup(false) }))
        } else {
            StatusStrip(saved.dvsaStatus, saved.dvlaStatus, onOpenDvsa, onOpenDvla)
            InfoCard {
                OutlinedTextField(
                    value = registration,
                    onValueChange = { registration = it },
                    // Reads "Enter Vehicle Registration" while empty and idle, "Vehicle Registration" once in use.
                    label = { Text(if (focused || registration.isNotEmpty()) "Vehicle Registration" else "Enter Vehicle Registration") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.search(registration, onOpenVehicle) }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.search(registration, onOpenVehicle) },
                        enabled = ui !is SearchUiState.Loading,
                        modifier = Modifier.weight(1.3f),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) { Text(if (ui is SearchUiState.Loading) "Searching..." else "Search", maxLines = 1, softWrap = false) }
                    OutlinedButton(
                        onClick = onOpenScan,
                        enabled = !reading,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) { Text("Scan", maxLines = 1, softWrap = false) }
                    OutlinedButton(
                        onClick = {
                            photoMessage = null
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !reading,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) { Text("Photo", maxLines = 1, softWrap = false) }
                }
                photoMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                (ui as? SearchUiState.Message)?.let { m ->
                    Text(m.text, color = MaterialTheme.colorScheme.error)
                    if (m.retryable) OutlinedButton(onClick = { vm.search(registration, onOpenVehicle) }) { Text("Retry") }
                }
            }
            Text("Garage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GarageFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { vm.setFilter(f) },
                        label = { Text(f.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            if (items != null && items.isEmpty()) {
                Text("Nothing here yet. Search a registration to add a vehicle.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items?.forEach { GarageRow(it, onClick = { onOpenVehicle(it.id) }) }
        }
    }
}

@Composable
private fun StatusStrip(dvsaStatus: String, dvlaStatus: String, onOpenDvsa: () -> Unit, onOpenDvla: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            // Tapping either half opens its set-up or edit screen, whether or not it is active yet.
            Row(
                Modifier.weight(1f).clickable(onClick = onOpenDvsa).padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("DVSA")
                Tag(statusLabel(dvsaStatus) + " \u203A")
            }
            Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Row(
                Modifier.weight(1f).clickable(onClick = onOpenDvla).padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("DVLA")
                Tag(statusLabel(dvlaStatus) + " \u203A")
            }
        }
    }
}

@Composable
private fun Welcome(
    context: Context,
    dvsaStatus: String,
    dvlaStatus: String,
    onOpenDvsa: () -> Unit,
    onOpenDvla: () -> Unit,
    onContinue: (() -> Unit)?,
) {
    Text(
        "Set up DVSA for MOT history, DVLA for tax status, or both. Tap a status to enter your details. You come back to this screen afterwards.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    InfoCard {
        Row(Modifier.fillMaxWidth().clickable(onClick = onOpenDvsa), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("DVSA: MOT history", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Tag(statusLabel(dvsaStatus) + " \u203A")
        }
        Text(
            "Live lookups by registration. Gives you make, model, fuel, recall status (where available), " +
                "MOT expiry and MOT history, including tests, results, mileage, failures and advisories.",
        )
        Text("Sign-up may take up to 5 working days.", style = MaterialTheme.typography.bodySmall)
        if (dvsaStatus == "NOT_SET") {
            Button(onClick = { context.openUrl(DVSA_SIGNUP_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Sign up with DVSA") }
            TextButton(onClick = onOpenDvsa) { Text("I have my details") }
        } else {
            OutlinedButton(onClick = onOpenDvsa, modifier = Modifier.fillMaxWidth()) { Text("Edit DVSA details") }
        }
    }
    InfoCard {
        Row(Modifier.fillMaxWidth().clickable(onClick = onOpenDvla), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("DVLA: tax status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Tag(statusLabel(dvlaStatus) + " \u203A")
        }
        Text("Adds tax status and tax due date. A DVLA key alone is enough to search vehicles. Without one, you enter the tax date yourself.")
        if (dvlaStatus == "NOT_SET") {
            OutlinedButton(onClick = { context.openUrl(DVLA_SIGNUP_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Sign up with DVLA") }
            TextButton(onClick = onOpenDvla) { Text("I have my key") }
        } else {
            OutlinedButton(onClick = onOpenDvla, modifier = Modifier.fillMaxWidth()) { Text("Edit DVLA key") }
        }
    }
    onContinue?.let { Button(onClick = it, modifier = Modifier.fillMaxWidth()) { Text("Continue to search") } }
}

@Composable
private fun GarageRow(item: GarageItem, onClick: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag(if (item.isOwned) "Mine" else "Searched")
                    if (item.isSample) Tag("SAMPLE DATA")
                }
                Text(item.registration?.let { RegistrationNormaliser.format(it) } ?: "No registration", fontWeight = FontWeight.SemiBold)
                Text(item.title, style = MaterialTheme.typography.bodyMedium)
                item.motExpiry?.let {
                    Text("MOT expiry ${formatDate(it)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
