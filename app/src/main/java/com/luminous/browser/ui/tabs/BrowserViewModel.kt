package com.luminous.browser.ui.tabs

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Owns the tab set for the lifetime of the screen and persists it through [SavedStateHandle], so
 * tabs survive configuration changes and process death (non-private tabs only).
 *
 * This class is deliberately thin: every decision lives in [TabState]'s pure functions and
 * [TabStateCodec], which are what the unit tests exercise. WebView ownership is *not* here — it
 * belongs to `TabWebViewStore`, because a WebView must never outlive the Activity.
 */
internal class BrowserViewModel(private val savedState: SavedStateHandle) : ViewModel() {

    var state by mutableStateOf(TabStateCodec.decode(readSaved()))
        private set

    /**
     * Applies a deep-link/launcher URL to the initial tab, but only when the session is a single,
     * untouched tab. Called once per composition; a no-op afterwards.
     */
    fun applyInitialUrl(url: String?) {
        if (url.isNullOrBlank()) return
        val only = state.tabs.singleOrNull() ?: return
        if (only.url != null) return
        state = state.updateTab(only.id) { it.copy(url = url, title = "Loading…") }
        persist()
    }

    fun activate(id: Long) {
        state = state.activate(id)
        persist()
    }

    fun addTab(privateTab: Boolean, url: String? = null, title: String = BrowserTab.DEFAULT_TITLE) {
        val tab = BrowserTab(
            id = BrowserTab.nextId(state.tabs),
            url = url?.takeIf { it.isNotBlank() },
            title = if (url.isNullOrBlank()) title else "Loading…",
            privateTab = privateTab
        )
        state = state.add(tab)
        persist()
    }

    fun closeTab(id: Long) {
        state = state.close(id)
        persist()
    }

    /** Navigation requested by the user (address bar, home button). `null` shows the start page. */
    fun navigateActive(url: String?) {
        val active = state.active
        state = state.updateTab(active.id) {
            it.copy(url = url, title = if (url == null) BrowserTab.DEFAULT_TITLE else "Loading…")
        }
        persist()
    }

    /** A committed navigation reported by the page itself (main frame finished). */
    fun onPageStarted(id: Long) {
        state = state.updateTab(id) { it.copy(isLoading = true) }
    }

    fun onPageFinished(
        id: Long,
        url: String,
        title: String,
        canGoBack: Boolean = false,
        canGoForward: Boolean = false
    ) {
        if (url.isBlank()) {
            state = state.updateTab(id) { it.copy(isLoading = false) }
            return
        }
        state = state.updateTab(id) {
            it.copy(
                url = url,
                title = title.ifBlank { url },
                isLoading = false,
                loaded = true,
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
        persist()
    }

    /**
     * History changed without a new committed load (back, forward, in-page navigation). Updates the
     * back/forward affordances only; it must never add a history entry.
     */
    fun onHistoryChanged(
        id: Long,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        state = state.updateTab(id) {
            it.copy(
                url = url.takeIf { value -> value.isNotBlank() } ?: it.url,
                title = title.ifBlank { it.title },
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
    }

    fun markLoaded(id: Long, loaded: Boolean) {
        state = state.markLoaded(id, loaded)
    }

    /** Called by the store when a tab's WebView is evicted: the tab will reload when reselected. */
    fun onEvicted(id: Long) {
        state = state.markLoaded(id, false)
    }

    private fun readSaved(): SavedTabs? {
        val ids = savedState.get<LongArray>(KEY_IDS)?.toList() ?: return null
        val urls = savedState.get<ArrayList<String>>(KEY_URLS) ?: return null
        val titles = savedState.get<ArrayList<String>>(KEY_TITLES) ?: return null
        return SavedTabs(
            ids = ids,
            urls = urls,
            titles = titles,
            activeId = savedState.get<Long>(KEY_ACTIVE) ?: ids.firstOrNull() ?: 0L
        )
    }

    private fun persist() {
        val saved = TabStateCodec.encode(state)
        savedState[KEY_IDS] = saved.ids.toLongArray()
        savedState[KEY_URLS] = ArrayList(saved.urls)
        savedState[KEY_TITLES] = ArrayList(saved.titles)
        savedState[KEY_ACTIVE] = saved.activeId
    }

    private companion object {
        const val KEY_IDS = "tabs.ids"
        const val KEY_URLS = "tabs.urls"
        const val KEY_TITLES = "tabs.titles"
        const val KEY_ACTIVE = "tabs.active"
    }
}
