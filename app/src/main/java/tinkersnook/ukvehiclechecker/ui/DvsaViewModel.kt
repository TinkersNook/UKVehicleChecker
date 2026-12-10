package tinkersnook.ukvehiclechecker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import tinkersnook.ukvehiclechecker.AppContainer
import tinkersnook.ukvehiclechecker.data.credentials.CredentialStore
import tinkersnook.ukvehiclechecker.data.credentials.DvsaCredentials
import tinkersnook.ukvehiclechecker.data.credentials.DvsaTokenClient
import tinkersnook.ukvehiclechecker.data.credentials.TokenResult
import tinkersnook.ukvehiclechecker.data.prefs.AppSettings
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.reminders.KeyReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DvsaViewModel(
    private val store: CredentialStore,
    private val settingsStore: SettingsStore,
    private val client: DvsaTokenClient,
    private val keyReminders: KeyReminderScheduler,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        settingsStore.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    /** Saves only when DVSA's sign-in service accepts the details. Nothing is logged. */
    fun testAndSave(c: DvsaCredentials, issuedOn: LocalDate, onSaved: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            when (val result = client.requestToken(c)) {
                is TokenResult.Ok -> {
                    store.save(c)
                    settingsStore.setDvsaStatus("ACTIVE", System.currentTimeMillis())
                    settingsStore.setSecretIssuedOn(issuedOn.toString())
                    keyReminders.reschedule()
                    onSaved()
                }
                is TokenResult.Rejected -> {
                    _message.value = "DVSA's sign-in service rejected these details (${result.code}). Check each value."
                    if (store.exists()) settingsStore.setDvsaStatus("NEEDS_ATTENTION", System.currentTimeMillis())
                }
                TokenResult.NetworkError -> _message.value = "Could not reach the sign-in service. Check your connection and try again."
                TokenResult.InvalidUrl -> _message.value =
                    "That does not look like DVSA's sign-in address. It should start with https://login.microsoftonline.com/ and end with /oauth2/v2.0/token."
            }
            _busy.value = false
        }
    }

    fun delete() {
        viewModelScope.launch {
            store.delete()
            settingsStore.setDvsaStatus("NOT_SET", null)
            settingsStore.setSecretIssuedOn(null)
            keyReminders.reschedule()
        }
    }

    companion object {
        fun factory(c: AppContainer) = viewModelFactory { initializer { DvsaViewModel(c.credentials, c.settings, c.dvsaTokens, c.keyReminders) } }
    }
}
