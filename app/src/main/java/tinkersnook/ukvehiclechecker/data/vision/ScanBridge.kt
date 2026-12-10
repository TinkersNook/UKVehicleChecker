package tinkersnook.ukvehiclechecker.data.vision

import kotlinx.coroutines.flow.MutableStateFlow

/** Hands the result of the Scan screen back to the search box on Home. Cleared once Home has used it. */
class ScanBridge {
    val pending = MutableStateFlow<ScanOutcome?>(null)
}
