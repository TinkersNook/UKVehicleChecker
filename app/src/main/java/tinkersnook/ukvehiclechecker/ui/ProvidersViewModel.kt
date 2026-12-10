package tinkersnook.ukvehiclechecker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import tinkersnook.ukvehiclechecker.AppContainer
import tinkersnook.ukvehiclechecker.data.local.ProviderEntity
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.domain.VehicleRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProvidersViewModel(private val repository: VehicleRepository, private val store: SettingsStore) : ViewModel() {
    val providers: StateFlow<List<ProviderEntity>> =
        repository.observeProviders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val defaults = ProviderLinks.providers.map { ProviderEntity(name = it.name, url = it.url, note = it.note, position = 0) }

    init {
        // The built-in list is added once. After that, removing a provider keeps it removed.
        viewModelScope.launch {
            if (!store.settings.first().providersSeeded) {
                repository.seedProviders(defaults)
                store.markProvidersSeeded()
            }
        }
    }

    fun add(name: String, url: String, note: String) {
        viewModelScope.launch { repository.addProvider(name, url, note) }
    }

    fun remove(id: Long) {
        viewModelScope.launch { repository.removeProvider(id) }
    }

    fun saveOrder(ids: List<Long>) {
        viewModelScope.launch { repository.saveProviderOrder(ids) }
    }

    fun restore() {
        viewModelScope.launch { repository.restoreProviders(defaults) }
    }

    companion object {
        fun factory(c: AppContainer) = viewModelFactory { initializer { ProvidersViewModel(c.repository, c.settings) } }
    }
}
