package tinkersnook.ukvehiclechecker.ui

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
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import tinkersnook.ukvehiclechecker.domain.recallStatusUnclear

@Composable
fun RecallsScreen(id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: OverviewViewModel = viewModel(key = id, factory = OverviewViewModel.factory(context.container, id))
    val data by vm.data.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val d = data
        if (d == null) {
            if (loaded) Text("Vehicle not found.") else LoadingBox()
            return@Column
        }
        Text("Recalls", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(d.vehicle.registrationCurrent?.let { RegistrationNormaliser.format(it) } ?: "")
        val status = d.attributes["outstandingRecallStatus"]
        val unclear = recallStatusUnclear(d.attributes)
        InfoCard(warn = unclear) {
            Text("DVSA status: ${status ?: "not checked"}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        InfoCard {
            Text("GOV.UK has a free recall checker. A manufacturer dealer can also check the VIN.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = { context.openUrl(ProviderLinks.RECALL_CHECK_URL) }, modifier = Modifier.fillMaxWidth()) {
                Text("Open the GOV.UK recall checker")
            }
        }
    }
}
