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
import tinkersnook.ukvehiclechecker.domain.ChecklistBuilder
import tinkersnook.ukvehiclechecker.domain.HistoryPatterns
import tinkersnook.ukvehiclechecker.domain.MileageCheck
import tinkersnook.ukvehiclechecker.domain.recallStatusUnclear

@Composable
fun ChecklistScreen(id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: ChecklistViewModel = viewModel(key = "check-$id", factory = ChecklistViewModel.factory(context.container, id))
    val state by vm.state.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val s = state
        if (s == null) {
            if (loaded) Text("Vehicle not found.") else LoadingBox()
            return@Column
        }
        val d = s.first
        val ticks = s.second.associate { it.itemKey to it.checked }
        val items = ChecklistBuilder.build(d.patterns, d.flags, recallStatusUnclear(d.attributes))
        val done = items.count { ticks[it.key] == true }
        Text("Buying checklist", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("$done of ${items.size} done")
        ChecklistBuilder.sections.forEach { section ->
            val inSection = items.filter { it.section == section }
            if (inSection.isNotEmpty()) {
                InfoCard {
                    Text(section, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    inSection.forEach { item ->
                        val checked = ticks[item.key] == true
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.toggle(item.key, !checked) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text(item.text, modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp))
                        }
                    }
                }
            }
        }
        Text(
            "General guidance for buying a used car, not advice about this car.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
