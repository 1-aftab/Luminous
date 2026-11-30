package com.luminous.browser.ui.tabs

/**
 * Immutable description of one browser tab.
 *
 * The previous implementation used `data class BrowserTab(var url, var title, ...)` inside a
 * `SnapshotStateList`. Mutating a `var` field of an item does not notify Compose, so the UI could
 * render stale titles and URLs. Every field here is `val`; a change is a new instance published
 * through [TabState], which Compose observes correctly.
 *
 * [loaded] tracks whether a live WebView for this tab is currently resident in the keep-alive
 * pool. It is `false` for a tab that has been evicted or restored from saved state; such a tab
 * reloads from [url] when it is next selected.
 */
internal data class BrowserTab(
    val id: Long,
    val url: String? = null,
    val title: String = DEFAULT_TITLE,
    val privateTab: Boolean = false,
    val isLoading: Boolean = false,
    val loaded: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
) {
    /** A tab with no URL shows the start page; its WebView (if any) stays resident but detached. */
    val showsStartPage: Boolean get() = url.isNullOrBlank()

    companion object {
        const val DEFAULT_TITLE = "New tab"

        /** Ids are derived from the existing list so they stay stable across save/restore. */
        fun nextId(tabs: List<BrowserTab>): Long = (tabs.maxOfOrNull { it.id } ?: 0L) + 1L
    }
}

/**
 * The complete, immutable tab set plus which tab is active.
 *
 * Every operation is a pure function returning a new state, so tab behaviour can be unit tested
 * on the JVM without a WebView, an Activity or Compose.
 */
internal data class TabState(
    val tabs: List<BrowserTab>,
    val activeId: Long
) {
    val active: BrowserTab get() = tabs.firstOrNull { it.id == activeId } ?: tabs.first()

    fun tabById(id: Long): BrowserTab? = tabs.firstOrNull { it.id == id }

    /** Replaces one tab in place, preserving order. Unknown ids are ignored. */
    fun replace(tab: BrowserTab): TabState =
        if (tabs.none { it.id == tab.id }) this
        else copy(tabs = tabs.map { if (it.id == tab.id) tab else it })

    fun updateTab(id: Long, transform: (BrowserTab) -> BrowserTab): TabState =
        tabById(id)?.let { replace(transform(it)) } ?: this

    /** Appends a tab and makes it active, matching "new tab opens in front". */
    fun add(tab: BrowserTab): TabState = copy(tabs = tabs + tab, activeId = tab.id)

    fun activate(id: Long): TabState = if (tabs.any { it.id == id }) copy(activeId = id) else this

    /**
     * Closes a tab. Closing the active tab activates its left neighbour (the previous behaviour);
     * closing the last remaining tab leaves a single fresh, non-private tab.
     */
    fun close(id: Long): TabState {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return this
        val remaining = tabs.filterNot { it.id == id }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab(id = BrowserTab.nextId(tabs), url = null)
            return TabState(tabs = listOf(fresh), activeId = fresh.id)
        }
        val nextActive = if (activeId == id) {
            remaining[(index - 1).coerceIn(0, remaining.lastIndex)].id
        } else {
            activeId
        }
        return TabState(tabs = remaining, activeId = nextActive)
    }

    /** Marks exactly [ids] as having a resident WebView; everything else becomes unloaded. */
    fun withResident(ids: Set<Long>): TabState =
        copy(tabs = tabs.map { it.copy(loaded = it.id in ids) })

    fun markLoaded(id: Long, loaded: Boolean): TabState =
        updateTab(id) { it.copy(loaded = loaded) }

    companion object {
        /** A single blank tab, used on first launch and when nothing can be restored. */
        fun fresh(): TabState = TabState(listOf(BrowserTab(id = 1L)), activeId = 1L)

        fun fresh(url: String?): TabState {
            val id = 1L
            return TabState(
                tabs = listOf(BrowserTab(id = id, url = url?.takeIf { it.isNotBlank() })),
                activeId = id
            )
        }
    }
}

/**
 * What survives process death. Private tabs are deliberately never included: restoring a private
 * session's URLs after the process is gone would contradict the promise that private browsing is
 * not recorded.
 */
internal data class SavedTabs(
    val ids: List<Long>,
    val urls: List<String>,
    val titles: List<String>,
    val activeId: Long
)

internal object TabStateCodec {

    fun encode(state: TabState): SavedTabs {
        val restorable = state.tabs.filterNot { it.privateTab }
        val activeId = if (restorable.any { it.id == state.activeId }) {
            state.activeId
        } else {
            restorable.firstOrNull()?.id ?: state.activeId
        }
        return SavedTabs(
            ids = restorable.map { it.id },
            urls = restorable.map { it.url.orEmpty() },
            titles = restorable.map { it.title },
            activeId = activeId
        )
    }

    /**
     * Rebuilds state from [saved], tolerating corrupt or partially missing data by falling back to
     * a single fresh tab rather than throwing. Restored tabs are unloaded: their WebViews are gone.
     */
    fun decode(saved: SavedTabs?): TabState {
        if (saved == null || saved.ids.isEmpty()) return TabState.fresh()
        val count = minOf(saved.ids.size, saved.urls.size, saved.titles.size)
        if (count == 0) return TabState.fresh()
        val tabs = (0 until count).map { index ->
            BrowserTab(
                id = saved.ids[index],
                url = saved.urls[index].takeIf { it.isNotBlank() },
                title = saved.titles[index].ifBlank { BrowserTab.DEFAULT_TITLE },
                privateTab = false,
                loaded = false
            )
        }
        val activeId = if (tabs.any { it.id == saved.activeId }) saved.activeId else tabs.first().id
        return TabState(tabs = tabs, activeId = activeId)
    }
}
