package tinkersnook.ukvehiclechecker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.domain.MileageCheck
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import java.util.Locale

@Composable
fun HistoryScreen(id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: OverviewViewModel = viewModel(key = id, factory = OverviewViewModel.factory(context.container, id))
    val data by vm.data.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val d = data
        if (d == null) {
            if (loaded) Text("Vehicle not found.") else LoadingBox()
            return@Column
        }
        Text("History and mileage", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(d.vehicle.registrationCurrent?.let { RegistrationNormaliser.format(it) } ?: "No registration")
            if (d.isSample) Tag("SAMPLE DATA")
        }
        d.checkedAt?.let { Text("Checked ${formatDateTime(it)}.", style = MaterialTheme.typography.bodySmall) }

        val refresh = d.latestRefresh
        if (refresh != null && refresh.status != "success") {
            InfoCard {
                Text("Last refresh failed", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                Text(
                    "${refresh.status.replace('_', ' ')}${refresh.errorCode?.let { " ($it)" } ?: ""}. " +
                        (d.checkedAt?.let { "Showing the data from ${formatDateTime(it)}." } ?: "No saved data to show."),
                )
                OutlinedButton(onClick = vm::refresh, enabled = !busy) { Text(if (busy) "Retrying..." else "Retry") }
            }
        }

        if (d.tests.isEmpty()) {
            Text(d.mot.date?.let { "No MOT test yet. The first one is due by ${formatDate(it.toString())}." } ?: "No MOT tests stored. Refresh from the vehicle screen to fetch them.")
        }
        val flags = d.flags.associateBy { it.testDate }
        val defectsByTest = d.defects.groupBy { it.motTestId }
        d.tests.forEach { test ->
            InfoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatDate(test.testDate), fontWeight = FontWeight.SemiBold)
                    Tag(test.result.lowercase().replaceFirstChar { it.uppercase() })
                }
                val miles = test.mileage?.let { String.format(Locale.UK, "%,d %s", it, test.mileageUnit ?: "") } ?: "No mileage"
                Text("$miles. ${test.expiryDate?.let { "Expires ${formatDate(it)}." } ?: "No expiry date."}")
                defectsByTest[test.id].orEmpty().forEach {
                    Text("${it.type.lowercase().replaceFirstChar { c -> c.uppercase() }}: ${it.text}", style = MaterialTheme.typography.bodySmall)
                }
                flags[test.testDate]?.let {
                    Text(
                        "Lower than the test before (${String.format(Locale.UK, "%,d", it.previousMileage)}). " +
                            "Worth asking the seller about. This is not proof of tampering.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        Text(
            (if (d.isSample) "Source: sample data. " else "") + "The app calculates the mileage comparison; the source does not.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
