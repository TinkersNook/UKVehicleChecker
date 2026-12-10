package tinkersnook.ukvehiclechecker.ui

import tinkersnook.ukvehiclechecker.ui.theme.LocalWarningColors
import android.content.Context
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tinkersnook.ukvehiclechecker.container
import java.io.File
import java.util.Locale
import kotlinx.coroutines.launch

private data class Sizes(val database: Long, val settings: Long, val cache: Long)

private fun measure(context: Context): Sizes {
    val db = context.getDatabasePath("vehicle-checker.db")
    val dbSize = listOf(db, File(db.path + "-wal"), File(db.path + "-shm")).sumOf { if (it.exists()) it.length() else 0L }
    val settings = File(context.filesDir, "datastore").walkTopDown().filter { it.isFile }.sumOf { it.length() }
    val cache = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    return Sizes(dbSize, settings, cache)
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.UK, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.UK, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun StorageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = context.container.repository
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var confirmReports by remember { mutableStateOf(false) }
    val sizes = remember(tick) { measure(context) }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Storage", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        InfoCard {
            Text("Used by this app (estimate)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Vehicles and saved reports"); Text(formatBytes(sizes.database))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Settings"); Text(formatBytes(sizes.settings))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Cache"); Text(formatBytes(sizes.cache))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", fontWeight = FontWeight.SemiBold)
                Text(formatBytes(sizes.database + sizes.settings + sizes.cache), fontWeight = FontWeight.SemiBold)
            }
            Text(
                "Notes, service records and reminders arrive in later phases and will get their own line.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfoCard {
            OutlinedButton(
                onClick = { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }; tick++ },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Clear cache") }
            Text(
                "Clears temporary files only. Saved reports, vehicles and settings stay.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        InfoCard {
            Button(
                onClick = { confirmReports = true },
                colors = ButtonDefaults.buttonColors(containerColor = LocalWarningColors.current.container, contentColor = LocalWarningColors.current.onContainer),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Delete all saved reports") }
            Text("Keeps your vehicles and their facts. Removes the saved MOT history.", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "To remove everything, use Android Settings, Apps, UK Vehicle Checker, Storage, Clear storage.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (confirmReports) {
        AlertDialog(
            onDismissRequest = { confirmReports = false },
            title = { Text("Delete all saved reports?") },
            text = { Text("This removes the saved MOT history for every vehicle. Vehicles and their facts stay.") },
            confirmButton = {
                TextButton(onClick = { confirmReports = false; scope.launch { repository.deleteAllReports(); tick++ } }) {
                    Text("Delete", color = LocalWarningColors.current.accent)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReports = false }) { Text("Cancel") } },
        )
    }
}
