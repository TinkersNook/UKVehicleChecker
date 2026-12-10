package tinkersnook.ukvehiclechecker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.domain.ChecklistBuilder
import tinkersnook.ukvehiclechecker.domain.DateSource
import tinkersnook.ukvehiclechecker.domain.HistoryPatterns
import tinkersnook.ukvehiclechecker.domain.MileageCheck
import tinkersnook.ukvehiclechecker.domain.OverviewData
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import tinkersnook.ukvehiclechecker.domain.ResolvedDate
import tinkersnook.ukvehiclechecker.domain.Staleness
import tinkersnook.ukvehiclechecker.domain.recallStatusUnclear
import tinkersnook.ukvehiclechecker.ui.theme.LocalWarningColors
import java.time.LocalDate
import java.time.Period
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val vm: OverviewViewModel = viewModel(key = id, factory = OverviewViewModel.factory(context.container, id))
    val data by vm.data.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var showDelete by rememberSaveable { mutableStateOf(false) }
    val d = data

    PullToRefreshBox(isRefreshing = busy, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (d == null) {
                if (loaded) Text("Vehicle not found.") else LoadingBox()
                return@Column
            }
            Header(d, onDelete = { showDelete = true })
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    d.checkedAt?.let { "Checked ${formatDateTime(it)}. Pull down to refresh." } ?: "No saved report. Pull down to fetch one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (d.checkedAt?.let { Staleness.isStale(it, System.currentTimeMillis()) } == true) Tag("Stale")
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            FactsCard(d, onOwnedChange = vm::setOwned)
            SummaryRow("Reminders and dates", "MOT ${dateText(d.mot).lowercase()}. Tax ${dateText(d.tax).lowercase()}.", enabled = true, onClick = { onOpen("dates") })
            SummaryRow("History and mileage", historySummary(d), enabled = true, onClick = { onOpen("history") })
            SummaryRow("Known faults", faultsSummary(d), enabled = true, onClick = { onOpen("faults") })
            SummaryRow("Recalls", recallSummary(d), enabled = true, onClick = { onOpen("recalls") }, warn = recallUnclear(d))
            SummaryRow("Buying checklist", checklistSummary(d), enabled = true, onClick = { onOpen("checklist") })
            SummaryRow("Ownership", "${d.serviceCount} service records. ${d.noteCount} notes.", enabled = true, onClick = { onOpen("ownership") })
            SummaryRow("Paid checks", "${ProviderLinks.providers.size} providers, links only.", enabled = true, onClick = { onOpen("checks") })
        }
    }

    if (showDelete && d != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete ${d.vehicle.registrationCurrent?.let { RegistrationNormaliser.format(it) } ?: "this vehicle"}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Deleting the vehicle removes everything stored about it on this phone: the DVSA and DVLA details, the saved MOT history, ${d.serviceCount} service records, ${d.noteCount} notes, checklist ticks, dates, and reminders, including any reminder notification still showing.")
                    OutlinedButton(onClick = { showDelete = false; vm.deleteReport() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete saved report only")
                    }
                    Text("Removes the saved MOT history only. Keeps the vehicle, its facts (including DVLA tax details), your dates and your records.", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = { showDelete = false; vm.deleteVehicle(onBack) },
                        colors = ButtonDefaults.buttonColors(containerColor = LocalWarningColors.current.container, contentColor = LocalWarningColors.current.onContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Delete vehicle and everything") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Header(d: OverviewData, onDelete: () -> Unit) {
    val reg = d.vehicle.registrationCurrent?.let { RegistrationNormaliser.format(it) } ?: "No registration"
    val name = listOfNotNull(d.attributes["make"], d.attributes["model"]).joinToString(" ") +
        (d.attributes["primaryColour"]?.let { " · $it" } ?: "")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(reg, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.bodyMedium)
                if (d.isSample) Tag("SAMPLE DATA")
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete this vehicle or its report", tint = LocalWarningColors.current.accent)
        }
    }
}

@Composable
private fun FactsCard(d: OverviewData, onOwnedChange: (Boolean) -> Unit) {
    val sourceLabel = if (d.isSample) "Sample data" else d.sourceLabels.ifBlank { "DVSA" }
    val latest = d.tests.firstOrNull()
    val first = d.attributes["firstRegistered"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val age = first?.let { Period.between(it, LocalDate.now()).years }
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = d.vehicle.isOwned, onCheckedChange = onOwnedChange)
            Text("This is my car")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fact("Fuel", d.attributes["fuel"] ?: "Unknown", sourceLabel, Modifier.weight(1f))
            Fact("Engine", d.attributes["engineCc"]?.toIntOrNull()?.let { String.format(Locale.UK, "%,d cc", it) } ?: "Unknown", sourceLabel, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fact("Age", age?.let { "$it years" } ?: "Unknown", first?.let { "First used ${it.year}" } ?: sourceLabel, Modifier.weight(1f))
            Fact(
                "Mileage",
                latest?.let { t -> t.mileage?.let { m -> String.format(Locale.UK, "%,d %s", m, t.mileageUnit ?: "") } } ?: "Unknown",
                latest?.let { "Last MOT, ${formatDate(it.testDate)}" } ?: sourceLabel,
                Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fact("MOT expiry", dateText(d.mot), dateNote(d.mot, d.motSourceLabel ?: sourceLabel), Modifier.weight(1f))
            Fact("Tax due", dateText(d.tax), listOfNotNull(d.attributes["taxStatus"], dateNote(d.tax, "DVLA")).joinToString(" · "), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Fact(label: String, value: String, note: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun dateText(r: ResolvedDate): String = when {
    r.conflict -> "Two dates"
    r.date != null -> formatDate(r.date.toString())
    else -> "Not set"
}

private fun dateNote(r: ResolvedDate, sourceLabel: String): String = when {
    r.conflict -> "Choose in Reminders and dates"
    r.source == DateSource.SOURCE -> sourceLabel
    r.source == DateSource.USER -> "Entered by you"
    else -> "Add in Reminders and dates"
}

/** Unknown or not checked is never shown as clear. */
private fun recallUnclear(d: OverviewData): Boolean = recallStatusUnclear(d.attributes)

private fun recallSummary(d: OverviewData): String =
    "DVSA status: ${d.attributes["outstandingRecallStatus"] ?: "not checked"}."

private fun historySummary(d: OverviewData): String {
    val last = d.tests.firstOrNull()
        ?: return d.mot.date?.let { "No MOT test yet. First one due by ${formatDate(it.toString())}." } ?: "No MOT tests stored."
    return "${d.tests.size} MOT tests. Last: ${last.result.lowercase()}, ${formatDate(last.testDate)}."
}

@Composable
private fun SummaryRow(title: String, summary: String, enabled: Boolean, onClick: (() -> Unit)? = null, warn: Boolean = false) {
    OutlinedCard(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
        colors = if (warn) {
            CardDefaults.outlinedCardColors(
                containerColor = LocalWarningColors.current.container,
                contentColor = LocalWarningColors.current.onContainer,
            )
        } else {
            CardDefaults.outlinedCardColors()
        },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        warn -> LocalWarningColors.current.onContainer
                        enabled -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (onClick != null) Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun faultsSummary(d: OverviewData): String {
    val patterns = d.patterns.size
    val flags = d.flags.size
    return when {
        d.tests.isEmpty() -> "No MOT history to look through yet."
        patterns == 0 && flags == 0 -> "No repeated items in this car's MOT history."
        else -> "$patterns repeated item${if (patterns == 1) "" else "s"}" +
            (if (flags > 0) ", $flags mileage flag${if (flags == 1) "" else "s"}" else "") + "."
    }
}

private fun checklistSummary(d: OverviewData): String {
    val total = ChecklistBuilder.build(d.patterns, d.flags, recallUnclear(d)).size
    return "${d.checklistDone} of $total done."
}
