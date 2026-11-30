package com.luminous.browser.privacy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Session-scoped blocking statistics, safe to write from WebView's interception threads and safe to
 * observe from Compose.
 *
 * Two buckets, never merged:
 *  - [normal] — requests blocked while browsing normally;
 *  - [privateBrowsing] — requests blocked in private tabs. This bucket is cleared when private
 *    browsing ends and is never added to [normal], so private activity cannot leave a trace and
 *    cannot inflate the numbers a normal tab shows.
 *
 * Updates are compare-and-set loops over immutable snapshots (`MutableStateFlow.update`), so no
 * increment is lost when several interception threads record at the same time — the previous
 * implementation used `@Volatile var` with `++`, which is a read-modify-write and therefore lossy.
 *
 * Nothing here is persisted: no file, no database, no `SavedStateHandle`. The counts live exactly as
 * long as the process, which is what "this session" means.
 */
internal class BlockingStats {

    private val normalCounts = MutableStateFlow(BlockingCounts.EMPTY)
    private val privateCounts = MutableStateFlow(BlockingCounts.EMPTY)

    /** Observable snapshot for normal browsing. Reading it from Compose recomposes on change. */
    val normal: StateFlow<BlockingCounts> = normalCounts.asStateFlow()

    /** Observable snapshot for private tabs. Never folded into [normal]. */
    val privateBrowsing: StateFlow<BlockingCounts> = privateCounts.asStateFlow()

    /** The bucket that belongs to the mode in front of the user. */
    fun forMode(privateTab: Boolean): StateFlow<BlockingCounts> =
        if (privateTab) privateBrowsing else normal

    /**
     * Records one blocked request.
     *
     * Called from exactly one place — the interception path — with the outcome that was actually
     * served, so allowed requests can never be counted and there is no second call site that could
     * count the same interception twice.
     */
    fun record(category: BlockCategory, kind: BlockedKind, inPrivateTab: Boolean) {
        if (category == BlockCategory.NONE) return
        val target = if (inPrivateTab) privateCounts else normalCounts
        target.update { snapshot -> snapshot.plus(category, kind) }
    }

    /** Zeroes both buckets — an explicit user action, and the only way normal counts decrease. */
    fun resetSession() {
        normalCounts.value = BlockingCounts.EMPTY
        privateCounts.value = BlockingCounts.EMPTY
    }

    /** Zeroes the private bucket. Called the moment private browsing ends. */
    fun clearPrivate() {
        privateCounts.value = BlockingCounts.EMPTY
    }
}
