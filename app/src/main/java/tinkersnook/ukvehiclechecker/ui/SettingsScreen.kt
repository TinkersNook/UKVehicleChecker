package tinkersnook.ukvehiclechecker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.data.prefs.AppSettings
import tinkersnook.ukvehiclechecker.domain.Appearance
import tinkersnook.ukvehiclechecker.domain.GarageOrder
import tinkersnook.ukvehiclechecker.ui.theme.Palettes
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onOpenStorage: () -> Unit, onOpenAbout: () -> Unit, onOpenDvsa: () -> Unit) {
    val store = LocalContext.current.container.settings
    val settings by store.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()

    // A lazy list so only the visible cards are built when the screen opens.
    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") { Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item(key = "garage") {
            InfoCard {
                Text("Garage order", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                RadioRow("Newest first", settings.garageOrder == GarageOrder.NEWEST_FIRST) { scope.launch { store.setGarageOrder(GarageOrder.NEWEST_FIRST) } }
                RadioRow("My cars first, then newest", settings.garageOrder == GarageOrder.MINE_FIRST) { scope.launch { store.setGarageOrder(GarageOrder.MINE_FIRST) } }
                Text(
                    "My cars are the vehicles marked \"This is my car\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "colours") {
            InfoCard {
                Text("Colours", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Appearance.entries.forEach { a ->
                    RadioRow(a.label, settings.appearance == a, trailing = { Swatches(Palettes.swatches(a, settings.customMain, settings.customAlert)) }) {
                        scope.launch { store.setAppearance(a) }
                    }
                }
                if (settings.appearance == Appearance.CUSTOM) {
                    SwatchPicker("Main colour", Palettes.mainChoices, settings.customMain) { scope.launch { store.setCustomMain(it) } }
                    SwatchPicker("Alert colour", Palettes.alertChoices, settings.customAlert) { scope.launch { store.setCustomAlert(it) } }
                }
                Text(
                    "Standard follows your phone's light or dark setting and, on Android 12 and later, its wallpaper colours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "reminders") { ReminderSections() }
        item(key = "dvsa") { DvsaCard(onOpenDvsa) }
        item(key = "dvla") { DvlaCard() }
        item(key = "storage") { LinkRow("Storage", "What the app stores on this phone.", onOpenStorage) }
        item(key = "about") { LinkRow("About", "Version, credits and licences.", onOpenAbout) }
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, trailing: @Composable () -> Unit = {}, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 12.dp).weight(1f))
        trailing()
    }
}

@Composable
private fun Swatches(colors: List<Color>) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        colors.forEach { Box(Modifier.size(16.dp).background(it).border(1.dp, MaterialTheme.colorScheme.outlineVariant)) }
    }
}

@Composable
private fun SwatchPicker(label: String, choices: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { c ->
            val isSelected = c == selected
            Box(
                Modifier.size(36.dp)
                    .background(Color(c), CircleShape)
                    .border(
                        if (isSelected) 3.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    )
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onPick(c) }),
            )
        }
    }
}

@Composable
fun LinkRow(title: String, summary: String, onClick: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
