package tinkersnook.ukvehiclechecker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import tinkersnook.ukvehiclechecker.AppContainer
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.domain.DateType
import tinkersnook.ukvehiclechecker.domain.DatesData
import tinkersnook.ukvehiclechecker.domain.ReminderDefaults
import tinkersnook.ukvehiclechecker.domain.ReminderSlot
import tinkersnook.ukvehiclechecker.domain.ResolvedDate
import tinkersnook.ukvehiclechecker.domain.VehicleRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DatesUi(val dates: DatesData, val defaults: ReminderDefaults, val promptShown: Boolean) {
    fun resolved(type: DateType): ResolvedDate = if (type == DateType.MOT) dates.mot else dates.tax
}

class DatesViewModel(
    private val repository: VehicleRepository,
    private val settingsStore: SettingsStore,
    private val id: String,
) : ViewModel() {
    val state: StateFlow<DatesUi?> =
        combine(repository.observeDates(id), settingsStore.settings) { dates, s ->
            DatesUi(dates, s.reminders, s.notificationPromptShown)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    fun setDate(type: DateType, date: LocalDate?) = run { repository.setUserDate(id, type, date) }
    fun resolve(type: DateType, useSource: Boolean) = run { repository.resolveConflict(id, type, useSource) }
    fun setCustom(type: DateType, enabled: Boolean) =
        run { repository.setCustomReminders(id, type, enabled, state.value?.defaults?.slots ?: ReminderDefaults().slots) }
    fun setSlot(type: DateType, slot: Int, value: ReminderSlot) = run { repository.updateReminderSlot(id, type, slot, value) }
    fun markPrompted() = run { settingsStore.markNotificationPrompted() }

    companion object {
        fun factory(c: AppContainer, id: String) = viewModelFactory { initializer { DatesViewModel(c.repository, c.settings, id) } }
    }
}
