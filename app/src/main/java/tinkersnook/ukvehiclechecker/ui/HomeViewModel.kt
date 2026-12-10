package tinkersnook.ukvehiclechecker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import tinkersnook.ukvehiclechecker.AppContainer
import tinkersnook.ukvehiclechecker.data.prefs.AppSettings
import tinkersnook.ukvehiclechecker.data.prefs.SettingsStore
import tinkersnook.ukvehiclechecker.data.source.NotApplicableReason
import tinkersnook.ukvehiclechecker.data.source.UnavailableReason
import tinkersnook.ukvehiclechecker.domain.GarageFilter
import tinkersnook.ukvehiclechecker.domain.GarageItem
import tinkersnook.ukvehiclechecker.domain.GarageSorter
import tinkersnook.ukvehiclechecker.domain.SearchOutcome
import tinkersnook.ukvehiclechecker.domain.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Message(val text: String, val retryable: Boolean) : SearchUiState
}

class HomeViewModel(
    private val repository: VehicleRepository,
    settingsStore: SettingsStore,
) : ViewModel() {
    /** Null until the saved settings have loaded, so the screen can wait instead of showing the sign-up screen. */
    val settings: StateFlow<AppSettings?> =
        settingsStore.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _setup = MutableStateFlow(false)

    /** True while the welcome screen keeps showing, so both DVSA and DVLA can be set up before searching. */
    val setup: StateFlow<Boolean> = _setup

    fun setSetup(on: Boolean) {
        _setup.value = on
    }

    private val _filter = MutableStateFlow(GarageFilter.ALL)
    val filter: StateFlow<GarageFilter> = _filter

    val garage: StateFlow<List<GarageItem>?> =
        combine(repository.observeGarage(), settingsStore.settings, _filter) { items, s, f ->
            GarageSorter.apply(items, s.garageOrder, f)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _ui = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val ui: StateFlow<SearchUiState> = _ui

    fun setFilter(filter: GarageFilter) {
        _filter.value = filter
    }

    fun search(raw: String, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            _ui.value = SearchUiState.Loading
            val outcome = repository.search(raw)
            if (outcome is SearchOutcome.Saved) {
                _ui.value = SearchUiState.Idle
                onSaved(outcome.vehicleId)
            } else {
                _ui.value = messageFor(outcome)
            }
        }
    }

    companion object {
        fun factory(c: AppContainer) = viewModelFactory { initializer { HomeViewModel(c.repository, c.settings) } }
    }
}

fun messageFor(outcome: SearchOutcome): SearchUiState.Message = when (outcome) {
    is SearchOutcome.Saved -> SearchUiState.Message("", false)
    SearchOutcome.InvalidInput ->
        SearchUiState.Message("Enter a registration using letters and numbers, up to 8 characters.", false)
    SearchOutcome.NoRecord ->
        SearchUiState.Message("No record found. This can be normal for new, exempt or out-of-coverage vehicles.", false)
    is SearchOutcome.NotApplicable -> SearchUiState.Message(
        when (outcome.reason) {
            NotApplicableReason.NOT_YET_DUE -> "No record expected yet: this vehicle is too new for a first MOT."
            NotApplicableReason.EXEMPT -> "No record expected: this vehicle may be exempt from MOT testing."
            NotApplicableReason.OUT_OF_COVERAGE -> "This source does not cover this vehicle."
        },
        false,
    )
    is SearchOutcome.Unavailable -> SearchUiState.Message(
        when (outcome.reason) {
            UnavailableReason.NETWORK_UNAVAILABLE -> "No connection. Try again when you are online."
            UnavailableReason.AUTH_REQUIRED -> "Your DVSA details were not accepted. Re-enter them in Settings."
            UnavailableReason.NOT_CONFIGURED -> "Sign up with DVSA and enter your details first."
            UnavailableReason.RATE_LIMITED -> "Too many lookups. Try again later."
            UnavailableReason.TERMS_UNCONFIRMED -> "This source is not enabled yet."
            UnavailableReason.SOURCE_UNAVAILABLE -> "The source is not available right now."
        },
        outcome.reason == UnavailableReason.NETWORK_UNAVAILABLE || outcome.reason == UnavailableReason.SOURCE_UNAVAILABLE,
    )
    is SearchOutcome.Failed -> SearchUiState.Message("The lookup failed (${outcome.code}).", outcome.retryable)
}
