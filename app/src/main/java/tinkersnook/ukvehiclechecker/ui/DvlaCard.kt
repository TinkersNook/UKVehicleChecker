package tinkersnook.ukvehiclechecker.ui

import tinkersnook.ukvehiclechecker.ui.theme.LocalWarningColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import java.time.Instant
import java.time.ZoneId

/** DVLA card: paste the API key from DVLA's email. Gives tax status, tax due date and, without DVSA details, MOT expiry. */
@Composable
fun DvlaCard(onSaved: () -> Unit = {}) {
    val context = LocalContext.current
    val vm: DvlaViewModel = viewModel(factory = DvlaViewModel.factory(context.container))
    val settings by vm.settings.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var key by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    val status = settings.dvlaStatus

    InfoCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("DVLA: tax status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Tag(statusLabel(status))
        }
        when (status) {
            "ACTIVE" -> {
                val lapse = settings.lastDvlaLookupAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().plusDays(90) }
                Text("Key saved encrypted on this phone. Last used ${settings.dvlaCheckedAt?.let { formatDateTime(it) } ?: "never"}.")
                Text(
                    "DVLA deletes a key that is not used for 90 days" +
                        (lapse?.let { ", so around ${formatDate(it.toString())} if you do not search again (estimate from DVLA's terms)." } ?: "."),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            "SAVED" -> Text("Key saved. It is checked the next time you search a registration.")
            "NEEDS_ATTENTION" -> Text("DVLA did not accept the saved key. Replace it, or delete it and apply for a new one.")
            else -> Text("Paste the API key from DVLA's email. It adds tax status and tax due date to each vehicle you search.")
        }
        if (status == "NOT_SET" || editing) {
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text("DVLA API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { vm.save(key) { key = ""; editing = false; onSaved() } },
                enabled = key.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save key") }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (status == "NOT_SET") {
                OutlinedButton(onClick = { context.openUrl(DVLA_SIGNUP_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Sign up with DVLA") }
            }
        } else {
            OutlinedButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) { Text("Replace key") }
            Button(
                onClick = { confirmDelete = true },
                colors = ButtonDefaults.buttonColors(containerColor = LocalWarningColors.current.container, contentColor = LocalWarningColors.current.onContainer),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Delete key") }
        }
        authError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete DVLA key?") },
            text = {
                Text(
                    "This removes the key from this phone. Saved vehicles, your dates and reminders stay. To check tax again you must " +
                        "enter a key. You will be asked for your fingerprint, face or phone PIN.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    val activity = context.findActivity()
                    if (activity == null) {
                        authError = "Could not open the phone security check."
                    } else {
                        authenticateThen(activity, "Delete DVLA key", onSuccess = { authError = null; vm.delete() }, onFailure = { authError = it })
                    }
                }) { Text("Confirm and delete", color = LocalWarningColors.current.accent) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

fun statusLabel(status: String): String = when (status) {
    "ACTIVE" -> "Active"
    "SAVED" -> "Saved"
    "NEEDS_ATTENTION" -> "Needs attention"
    else -> "Not Set"
}
