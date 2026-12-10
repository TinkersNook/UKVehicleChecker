package tinkersnook.ukvehiclechecker.ui

import tinkersnook.ukvehiclechecker.ui.theme.LocalWarningColors
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.data.local.ProviderEntity
import tinkersnook.ukvehiclechecker.domain.ProviderInput
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Links only. The list is the user's: remove providers, add their own, and drag the handle to reorder. */
@Composable
fun PaidChecksScreen(id: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val overview: OverviewViewModel = viewModel(key = id, factory = OverviewViewModel.factory(context.container, id))
    val vm: ProvidersViewModel = viewModel(factory = ProvidersViewModel.factory(context.container))
    val data by overview.data.collectAsStateWithLifecycle()
    val stored by vm.providers.collectAsStateWithLifecycle()
    var list by remember { mutableStateOf(stored) }
    LaunchedEffect(stored) { list = stored }
    var copied by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<ProviderEntity?>(null) }

    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromIndex = list.indexOfFirst { it.id == from.key }
        val toIndex = list.indexOfFirst { it.id == to.key }
        if (fromIndex >= 0 && toIndex >= 0) list = list.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
    }
    val reg = data?.vehicle?.registrationCurrent

    LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") {
            Text("Paid checks", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item(key = "intro") {
            InfoCard {
                Text("What they add", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("A paid check can show outstanding finance, theft and insurance write-offs.")
                if (reg != null) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Registration", reg))
                            copied = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (copied) "Copied ${RegistrationNormaliser.format(reg)}" else "Copy ${RegistrationNormaliser.format(reg)}") }
                    Text("Paste it on your chosen provider's website.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item(key = "header") {
            Text("Providers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(list, key = { it.id }) { p ->
            ReorderableItem(reorderState, key = p.id) {
                InfoCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Menu,
                            contentDescription = "Drag to reorder ${p.name}",
                            modifier = Modifier
                                .draggableHandle(onDragStopped = { vm.saveOrder(list.map { it.id }) })
                                .padding(12.dp)
                                .size(24.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.SemiBold)
                            if (p.note.isNotBlank()) Text(p.note, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { removing = p }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove ${p.name}", tint = LocalWarningColors.current.accent)
                        }
                    }
                    OutlinedButton(onClick = { context.openUrl(p.url) }, modifier = Modifier.fillMaxWidth()) { Text("Open website") }
                }
            }
        }
        item(key = "add") {
            Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("Add a provider") }
        }
        item(key = "restore") {
            TextButton(onClick = { vm.restore() }) { Text("Restore the original list") }
        }
        item(key = "footer") {
            Text(
                "Prices and guarantees change, so read the provider's own terms.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (adding) AddProviderDialog(onSave = { name, url, note -> vm.add(name, url, note); adding = false }, onDismiss = { adding = false })
    removing?.let { p ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${p.name}?") },
            text = { Text("This only changes your list. You can restore the original providers later.") },
            confirmButton = { TextButton(onClick = { vm.remove(p.id); removing = null }) { Text("Remove", color = LocalWarningColors.current.accent) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AddProviderDialog(onSave: (String, String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val url = ProviderInput.normaliseUrl(address)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a provider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Website address") },
                    singleLine = true,
                    isError = address.isNotBlank() && url == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && url != null, onClick = { url?.let { onSave(name, it, note) } }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
