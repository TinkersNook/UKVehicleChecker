package tinkersnook.ukvehiclechecker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import tinkersnook.ukvehiclechecker.AppContainer
import tinkersnook.ukvehiclechecker.data.prefs.AppSettings
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.domain.DeliveryTime
import tinkersnook.ukvehiclechecker.domain.ReminderSlot
import tinkersnook.ukvehiclechecker.domain.RepeatSettings
import tinkersnook.ukvehiclechecker.reminders.KeyReminderScheduler
import tinkersnook.ukvehiclechecker.reminders.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RemindersViewModel(
    private val store: SettingsStore,
    private val scheduler: ReminderScheduler,
    private val keyReminders: KeyReminderScheduler,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private fun apply(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            scheduler.rescheduleAll()
            keyReminders.reschedule()
        }
    }

    fun setSlot(index: Int, slot: ReminderSlot) = apply { store.setDefaultSlot(index, slot) }
    fun setDelivery(time: DeliveryTime) = apply { store.setDelivery(time) }
    fun setRepeat(repeat: RepeatSettings) = apply { store.setRepeat(repeat) }

    companion object {
        fun factory(c: AppContainer) = viewModelFactory { initializer { RemindersViewModel(c.settings, c.reminders, c.keyReminders) } }
    }
}
