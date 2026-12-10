package tinkersnook.ukvehiclechecker.ui

import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import tinkersnook.ukvehiclechecker.container
import tinkersnook.ukvehiclechecker.data.credentials.CredentialValidator
import tinkersnook.ukvehiclechecker.data.credentials.DvsaCredentials
import java.time.LocalDate

// Unverified: this is the sign-up form address from the DVSA registration page; it was not opened from the app.
private const val DVSA_FORM_URL = "https://submit.forms.service.gov.uk/form/2382/register-for-mot-history-api/7519"

@Composable
fun DvsaDetailsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: DvsaViewModel = viewModel(factory = DvsaViewModel.factory(context.container))
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val saved by vm.settings.collectAsStateWithLifecycle()

    // Secrets are kept in plain remembered state, never in saved instance state.
    var clientId by remember { mutableStateOf("") }
    var clientSecret by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("") }
    var tokenUrl by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var issuedOn by remember { mutableStateOf(LocalDate.now()) }
    var pickingDate by remember { mutableStateOf(false) }

    // Keep these fields out of screenshots and the recent-apps preview while the screen is open.
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    val credentials = DvsaCredentials(clientId.trim(), clientSecret.trim(), scope.trim(), tokenUrl.trim(), apiKey.trim())

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("DVSA: enter your details", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        InfoCard {
            Text("1. Sign up with DVSA (for MOT history)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Approval can take up to 5 working days. Read DVSA's privacy notice first.")
            OutlinedButton(onClick = { context.openUrl(DVSA_FORM_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Open DVSA sign-up") }
        }
        InfoCard {
            Text("2. Paste the five values from DVSA's email", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Field("Client ID", clientId) { clientId = it }
            Field("Client secret", clientSecret, secret = true) { clientSecret = it }
            Field("API key", apiKey, secret = true) { apiKey = it }
            Field("Scope URL", scope) { scope = it }
            Field("Access token URL", tokenUrl) { tokenUrl = it }
        }
        InfoCard {
            Text("Date DVSA issued your details", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(onClick = { pickingDate = true }) { Text(formatDate(issuedOn.toString())) }
            Button(
                onClick = { vm.testAndSave(credentials, issuedOn, onBack) },
                enabled = !busy && CredentialValidator.allFilled(credentials),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (busy) "Testing..." else "Test details") }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text(
                "Status: " + when (saved.dvsaStatus) {
                    "ACTIVE" -> "details saved and accepted"
                    "NEEDS_ATTENTION" -> "saved details were not accepted"
                    else -> "not set"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            "Stored encrypted on this phone only. These details are personal to you. Do not share them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (pickingDate) {
        DatePickDialog(initial = issuedOn, onSave = { issuedOn = it; pickingDate = false }, onDismiss = { pickingDate = false })
    }
}

@Composable
private fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
    )
}
