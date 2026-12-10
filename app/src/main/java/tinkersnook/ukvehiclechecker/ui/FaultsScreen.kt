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
import tinkersnook.ukvehiclechecker.domain.HistoryPatterns
import tinkersnook.ukvehiclechecker.domain.MileageCheck
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import java.util.Locale

@Composable
fun FaultsScreen(id: String, onBack: () -> Unit) {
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
        Text("Known faults", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(d.vehicle.registrationCurrent?.let { RegistrationNormaliser.format(it) } ?: "")
        val patterns = d.patterns
        val flags = d.flags
        val fails = d.tests.filter { it.result.contains("FAIL", ignoreCase = true) }
        InfoCard {
            Text("From this car's own MOT history", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Items that came up in more than one test. A pattern is a reason to ask questions, not proof of a fault.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (d.tests.isEmpty()) Text("No MOT tests are stored for this vehicle yet.")
            else if (patterns.isEmpty()) Text("No item appeared in more than one test.")
        }
        patterns.forEach { p ->
            InfoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Tag("${p.tests} tests")
                }
                Text(p.label, fontWeight = FontWeight.SemiBold)
                Text(
                    p.occurrences.joinToString { "${formatDate(it.testDate)} (${it.type.lowercase()})" },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (flags.isNotEmpty()) {
            InfoCard {
                Text("Mileage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                flags.forEach { f ->
                    val unit = d.tests.firstOrNull { it.testDate == f.testDate }?.mileageUnit.orEmpty()
                    Text(
                        "${formatDate(f.testDate)}: ${String.format(Locale.UK, "%,d", f.mileage)} $unit, lower than " +
                            "${String.format(Locale.UK, "%,d", f.previousMileage)} at ${formatDate(f.previousTestDate)}.",
                    )
                }
                Text("Worth asking the seller about. It is not proof of tampering.", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (fails.isNotEmpty()) {
            InfoCard {
                Text("Failed tests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                fails.forEach { t ->
                    Text(formatDate(t.testDate), fontWeight = FontWeight.SemiBold)
                    d.defects.filter { it.motTestId == t.id && !it.type.equals("ADVISORY", true) }.forEach {
                        Text("${it.type.lowercase().replaceFirstChar { c -> c.uppercase() }}: ${it.text}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        InfoCard {
            Text("Faults known for this model", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "This app has no database of model faults. Owners' and specialists' reports for this make, model and year are " +
                    "worth reading, but treat them as anecdotes.",
                style = MaterialTheme.typography.bodySmall,
            )
            val name = listOfNotNull(d.attributes["make"], d.attributes["model"]).joinToString(" ")
            OutlinedButton(
                onClick = { context.openUrl(ProviderLinks.webSearch("$name common faults")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Search the web for ${name.ifBlank { "this model" }} faults") }
        }
    }
}
