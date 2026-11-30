package com.luminous.browser.privacy

import androidx.lifecycle.ViewModel

/**
 * Holds [BlockingStats] for the lifetime of the screen.
 *
 * A ViewModel is the smallest thing that survives a configuration change, so rotating the phone no
 * longer resets the numbers (the old instance went away with the Activity). It deliberately does not
 * use a `SavedStateHandle`: session counts must die with the process instead of being written into a
 * saved-state bundle or any file.
 */
internal class BlockingStatsViewModel : ViewModel() {
    val stats = BlockingStats()
}
