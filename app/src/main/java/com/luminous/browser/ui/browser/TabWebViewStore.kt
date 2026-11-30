package com.luminous.browser.ui.browser

import com.luminous.browser.ui.tabs.BrowserTab

/**
 * A page instance owned by the browser rather than by composition.
 *
 * Deliberately free of Android types so the keep-alive policy can be unit tested with fakes.
 * The Android implementation (`WebViewPageHandle`) adds the actual `View`.
 */
internal interface PageHandle {
    val tabId: Long
    val privateTab: Boolean

    /** Page is no longer visible. Must not destroy anything. */
    fun pausePage()

    /** Page is visible again. Must not reload or reset history. */
    fun resumePage()

    /** Page is being discarded (tab closed, pool released, activity finishing). Idempotent. */
    fun destroyPage()
}

/**
 * Bounded LRU keep-alive for page instances.
 *
 * Why this exists: a WebView costs roughly 25–50 MB. Keeping one per tab unbounded is how
 * browser prototypes get killed on a 2 GB phone. Keeping only one is what made every tab switch a
 * full reload. This holds at most [maxLivePerPool] pages per privacy mode, evicting the least
 * recently used first.
 *
 * Guarantees relied on by the UI:
 *  - `obtain` returns the *same* instance for a tab that is already resident, so switching back to
 *    a tab preserves its loaded page, scroll position and back/forward list.
 *  - the tab being obtained is always the most recently used, so it can never be its own eviction
 *    victim.
 *  - every eviction, release and pool release destroys the handle exactly once.
 *  - private and normal pages live in separate pools, so a private page can never be handed back
 *    after the user has left private mode.
 */
internal class TabWebViewStore(
    private val maxLivePerPool: Int = defaultMaxLive(smallestScreenWidthDp = 0),
    private val onEvicted: (Long) -> Unit = {},
    private val factory: (BrowserTab) -> PageHandle
) {

    private val pools = HashMap<Boolean, LinkedHashMap<Long, PageHandle>>()

    /** Pages resident in the pool for [privateTab], most recently used last. Test/debug aid. */
    fun residentIds(privateTab: Boolean): List<Long> =
        pools[privateTab]?.keys?.toList() ?: emptyList()

    fun residentCount(privateTab: Boolean): Int = pools[privateTab]?.size ?: 0

    fun resident(tabId: Long, privateTab: Boolean): PageHandle? = pools[privateTab]?.get(tabId)

    /**
     * Returns the resident page for [tab], creating it if necessary and promoting it to
     * most-recently-used. Evicts and destroys least-recently-used pages beyond the cap.
     */
    fun obtain(tab: BrowserTab): PageHandle {
        val pool = poolFor(tab.privateTab)
        // LinkedHashMap in access order: the lookup itself marks this tab as most recently used.
        pool[tab.id]?.let { return it }

        val created = factory(tab)
        pool[tab.id] = created

        while (pool.size > maxLivePerPool) {
            val eldest = pool.entries.iterator().next()
            pool.remove(eldest.key)
            eldest.value.destroyPage()
            onEvicted(eldest.key)
        }
        return created
    }

    /** Destroys and forgets one page (tab closed, or its mode left). Safe for unknown ids. */
    fun release(tabId: Long, privateTab: Boolean) {
        val pool = pools[privateTab] ?: return
        val handle = pool.remove(tabId) ?: return
        handle.destroyPage()
    }

    /** Destroys every page of one privacy mode. Used when crossing the private boundary. */
    fun releasePool(privateTab: Boolean) {
        val pool = pools.remove(privateTab) ?: return
        pool.values.forEach { it.destroyPage() }
        pool.clear()
    }

    /** Destroys everything. Called when the Activity is really going away. */
    fun releaseAll() {
        pools.values.forEach { pool ->
            pool.values.forEach { it.destroyPage() }
            pool.clear()
        }
        pools.clear()
    }

    /** Pauses every resident page (Activity stopped). Cheap and idempotent by contract. */
    fun pauseAll() = pools.values.forEach { pool -> pool.values.forEach { it.pausePage() } }

    private fun poolFor(privateTab: Boolean): LinkedHashMap<Long, PageHandle> =
        pools.getOrPut(privateTab) { LinkedHashMap(0, 0.75f, true) }

    companion object {
        /**
         * Phones keep three pages, tablets five. Small enough that the browser is not the biggest
         * memory consumer on a mid-range phone, large enough that normal tab hopping never reloads.
         * Treated as a tunable constant; Phase 4 measures real footprints and revisits it.
         */
        fun defaultMaxLive(smallestScreenWidthDp: Int): Int =
            if (smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP) 5 else 3

        const val TABLET_MIN_WIDTH_DP = 600
    }
}
