package tinkersnook.ukvehiclechecker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat

private const val OGL_URL = "https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/"
private const val APACHE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val info = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull() }
    val versionName = info?.versionName ?: "unknown"
    val build = info?.let { PackageInfoCompat.getLongVersionCode(it) }?.toString() ?: "unknown"

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("About", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        InfoCard {
            Text("UK Vehicle Checker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Version $versionName (build $build)")
            Text("A free personal project. No account, no adverts, no analytics.", style = MaterialTheme.typography.bodySmall)
            if (PROJECT_URL.isNotBlank()) {
                OutlinedButton(onClick = { context.openUrl(PROJECT_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Project page") }
            }
            if (UPDATES_URL.isNotBlank()) {
                OutlinedButton(onClick = { context.openUrl(UPDATES_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Check for updates") }
            }
        }
        InfoCard {
            Text("Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Vehicle and MOT details come from the DVSA MOT history API, using your own DVSA details.")
            Text("Contains public sector information licensed under the Open Government Licence v3.0.")
            OutlinedButton(onClick = { context.openUrl(OGL_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Open Government Licence v3.0") }
            Text("This app is not affiliated with or endorsed by DVSA or DVLA.", style = MaterialTheme.typography.bodySmall)
        }
        InfoCard {
            Text("Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Your DVSA details are stored encrypted on this phone and never leave it except to sign in to DVSA.")
            Text("Registrations you search are sent to DVSA, and to DVLA if you saved a DVLA key, together with your own key, so they can link searches to you.")
            Text("The app is not backed up. Uninstalling it deletes everything, including your saved details.")
            Text("Reading a registration from a picture uses Tesseract, an open-source text reader, on this phone. The picture and the text stay on the phone and are not saved or sent anywhere.")
        }
        InfoCard {
            Text("Licence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("This app is free software under the GNU Affero General Public License, version 3 or later. Anyone may use, change and share it, but a changed version must be shared under the same licence with its source code. The name and icon are not licensed for other products.")
            Text("Parts of the code and artwork were made with generative AI tools.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { context.openUrl(LICENCE_URL) }, modifier = Modifier.fillMaxWidth()) { Text("GNU licences") }
        }
        InfoCard {
            Text("Open-source software", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Built with Kotlin, kotlinx.coroutines and the AndroidX libraries (Compose, Material 3, Navigation, Lifecycle, Room, DataStore, WorkManager, Biometric), all under the Apache License 2.0.")
            Text("Reading plates from pictures uses Tesseract and Leptonica, and the camera uses CameraX, all under the Apache License 2.0 or similar open licences.")
            OutlinedButton(onClick = { context.openUrl(APACHE_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Apache License 2.0") }
        }
    }
}
