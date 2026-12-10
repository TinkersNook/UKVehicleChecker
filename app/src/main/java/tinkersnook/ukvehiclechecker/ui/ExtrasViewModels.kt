package tinkersnook.ukvehiclechecker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import tinkersnook.ukvehiclechecker.AppContainer
import tinkersnook.ukvehiclechecker.data.local.ChecklistTickEntity
import tinkersnook.ukvehiclechecker.data.local.NoteEntity
import tinkersnook.ukvehiclechecker.data.local.ServiceRecordEntity
import tinkersnook.ukvehiclechecker.domain.OverviewData
import tinkersnook.ukvehiclechecker.domain.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChecklistViewModel(private val repository: VehicleRepository, private val id: String) : ViewModel() {
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded

    val state: StateFlow<Pair<OverviewData, List<ChecklistTickEntity>>?> =
        combine(repository.observeOverview(id), repository.observeTicks(id)) { data, ticks -> data?.let { it to ticks } }
            .onEach { _loaded.value = true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggle(key: String, checked: Boolean) {
        viewModelScope.launch { repository.setTick(id, key, checked) }
    }

    companion object {
        fun factory(c: AppContainer, id: String) = viewModelFactory { initializer { ChecklistViewModel(c.repository, id) } }
    }
}

class OwnershipViewModel(private val repository: VehicleRepository, private val id: String) : ViewModel() {
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded

    val data: StateFlow<OverviewData?> =
        repository.observeOverview(id).onEach { _loaded.value = true }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val records: StateFlow<List<ServiceRecordEntity>> =
        repository.observeServiceRecords(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val notes: StateFlow<List<NoteEntity>> =
        repository.observeNotes(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveRecord(record: ServiceRecordEntity) {
        viewModelScope.launch { repository.saveServiceRecord(record) }
    }

    fun deleteRecord(recordId: Long) {
        viewModelScope.launch { repository.deleteServiceRecord(recordId) }
    }

    fun saveNote(note: NoteEntity) {
        viewModelScope.launch { repository.saveNote(note) }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch { repository.deleteNote(noteId) }
    }

    companion object {
        fun factory(c: AppContainer, id: String) = viewModelFactory { initializer { OwnershipViewModel(c.repository, id) } }
    }
}
