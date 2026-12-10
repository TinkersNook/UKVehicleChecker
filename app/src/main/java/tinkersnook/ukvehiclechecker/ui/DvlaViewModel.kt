package tinkersnook.ukvehiclechecker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import tinkersnook.ukvehiclechecker.AppContainer
import tinkersnook.ukvehiclechecker.data.credentials.DvlaKeyStore
import tinkersnook.ukvehiclechecker.data.prefs.AppSettings
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.domain.DvlaKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DvlaViewModel(private val store: DvlaKeyStore, private val settingsStore: SettingsStore) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        settingsStore.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    /** The key is only checked by using it: the first search that reaches DVLA marks it Active or Needs attention. */
    fun save(key: String, onSaved: () -> Unit) {
        if (!DvlaKey.isPlausible(key)) {
            _message.value = "That does not look like a key. Paste it exactly as it appears in DVLA's email, with no spaces."
            return
        }
        viewModelScope.launch {
            store.save(key.trim())
            settingsStore.setDvlaStatus("SAVED", System.currentTimeMillis())
            _message.value = null
            onSaved()
        }
    }

    fun delete() {
        viewModelScope.launch {
            store.delete()
            settingsStore.setDvlaStatus("NOT_SET", null)
            settingsStore.setLastDvlaLookup(null)
        }
    }

    companion object {
        fun factory(c: AppContainer) = viewModelFactory { initializer { DvlaViewModel(c.dvlaKeys, c.settings) } }
    }
}
