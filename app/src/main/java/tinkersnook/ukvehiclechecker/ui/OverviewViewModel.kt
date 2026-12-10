package tinkersnook.ukvehiclechecker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import tinkersnook.ukvehiclechecker.AppContainer
import tinkersnook.ukvehiclechecker.domain.OverviewData
import tinkersnook.ukvehiclechecker.domain.SearchOutcome
import tinkersnook.ukvehiclechecker.domain.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OverviewViewModel(private val repository: VehicleRepository, private val id: String) : ViewModel() {
    private val _loaded = MutableStateFlow(false)

    /** False until the first result arrives, so screens can show progress instead of "not found". */
    val loaded: StateFlow<Boolean> = _loaded

    val data: StateFlow<OverviewData?> =
        repository.observeOverview(id).onEach { _loaded.value = true }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun setOwned(owned: Boolean) {
        viewModelScope.launch { repository.setOwned(id, owned) }
    }

    fun refresh() {
        viewModelScope.launch {
            _busy.value = true
            val outcome = repository.refresh(id)
            _message.value = if (outcome is SearchOutcome.Saved) "Updated." else messageFor(outcome).text
            _busy.value = false
        }
    }

    fun deleteReport() {
        viewModelScope.launch { repository.deleteReport(id) }
    }

    fun deleteVehicle(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteVehicle(id)
            onDone()
        }
    }

    companion object {
        fun factory(c: AppContainer, id: String) = viewModelFactory { initializer { OverviewViewModel(c.repository, id) } }
    }
}
