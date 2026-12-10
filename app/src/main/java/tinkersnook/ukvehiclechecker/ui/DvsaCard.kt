package tinkersnook.ukvehiclechecker.ui

import tinkersnook.ukvehiclechecker.ui.theme.LocalWarningColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.domain.KeyDeadline
import tinkersnook.ukvehiclechecker.domain.KeyDeadlines
import java.time.LocalDate
import java.time.ZoneId

/** DVSA card for Keys and reminders: state, replace, and delete behind a confirmation and Android's own security check. */
@Composable
fun DvsaCard(onOpenDvsa: () -> Unit) {
    val context = LocalContext.current
    val vm: DvsaViewModel = viewModel(factory = DvsaViewModel.factory(context.container))
    val settings by vm.settings.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    InfoCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("DVSA: MOT history", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Tag(
                when (settings.dvsaStatus) {
                    "ACTIVE" -> "Active"
                    "NEEDS_ATTENTION" -> "Needs attention"
                    else -> "Not Set"
                },
            )
        }
        when (settings.dvsaStatus) {
            "ACTIVE" -> {
                val zone = ZoneId.systemDefault()
                val inactivity = KeyDeadlines.due(KeyDeadline.INACTIVITY, null, settings.lastLookupAt, zone)
                val secret = KeyDeadlines.due(KeyDeadline.SECRET_EXPIRY, settings.secretIssuedOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, null, zone)
                Text("Details saved encrypted on this phone. Last checked ${settings.dvsaCheckedAt?.let { formatDateTime(it) } ?: "never"}.")
                Text(
                    "Last lookup: ${settings.lastLookupAt?.let { formatDateTime(it) } ?: "none yet"}." +
                        (inactivity?.let { " The key may be revoked around ${formatDate(it.toString())} if unused (estimate)." } ?: "") +
                        (secret?.let { " Secret expires around ${formatDate(it.toString())} (estimate)." } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            "NEEDS_ATTENTION" -> Text("DVSA did not accept the saved details. Replace them, or delete them and sign up again.")
            else -> Text("No details saved. Sign up with DVSA, then enter the five values from its email.")
        }
        if (settings.dvsaStatus == "NOT_SET") {
            Button(onClick = onOpenDvsa, modifier = Modifier.fillMaxWidth()) { Text("Enter my details") }
        } else {
            OutlinedButton(onClick = onOpenDvsa, modifier = Modifier.fillMaxWidth()) { Text("Update details") }
            Button(
                onClick = { confirmDelete = true },
                colors = ButtonDefaults.buttonColors(containerColor = LocalWarningColors.current.container, contentColor = LocalWarningColors.current.onContainer),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Delete details") }
        }
        authError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete DVSA details?") },
            text = {
                Text(
                    "This removes your client ID, secret, scope, token URL and API key from this phone. " +
                        "Saved vehicles, your dates and reminders stay. To look up vehicles again you must re-enter the details. " +
                        "You will be asked for your fingerprint, face or phone PIN.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    val activity = context.findActivity()
                    if (activity == null) {
                        authError = "Could not open the phone security check."
                    } else {
                        authenticateThen(activity, "Delete DVSA details", onSuccess = { authError = null; vm.delete() }, onFailure = { authError = it })
                    }
                }) { Text("Confirm and delete", color = LocalWarningColors.current.accent) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
