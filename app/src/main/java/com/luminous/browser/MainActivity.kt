package com.luminous.browser

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.view.WindowCompat
import com.luminous.browser.data.Bookmark
import com.luminous.browser.data.BrowserDatabase
import com.luminous.browser.data.BrowserPreferences
import com.luminous.browser.data.BrowserSettings
import com.luminous.browser.data.HistoryEntry
import com.luminous.browser.privacy.HistoryPolicy
import com.luminous.browser.privacy.RequestBlocker
import com.luminous.browser.ui.browser.DESKTOP_USER_AGENT
import com.luminous.browser.ui.browser.LatestPageCallbacks
import com.luminous.browser.ui.browser.TabWebViewHost
import com.luminous.browser.ui.browser.TabWebViewStore
import com.luminous.browser.ui.browser.createPageHandle
import com.luminous.browser.ui.components.LuminousSheet
import com.luminous.browser.ui.screens.BookmarksContent
import com.luminous.browser.ui.screens.BrowserBottomBar
import com.luminous.browser.ui.screens.BrowserTopBar
import com.luminous.browser.ui.screens.EnginePickerDialog
import com.luminous.browser.ui.screens.FindBar
import com.luminous.browser.ui.screens.HistoryContent
import com.luminous.browser.ui.screens.HomeScreen
import com.luminous.browser.ui.screens.MoreContent
import com.luminous.browser.ui.screens.PrivacyContent
import com.luminous.browser.ui.screens.SettingsContent
import com.luminous.browser.ui.screens.TabSwitcherContent
import com.luminous.browser.ui.tabs.BrowserTab
import com.luminous.browser.ui.tabs.BrowserViewModel
import com.luminous.browser.ui.theme.Ink
import com.luminous.browser.ui.theme.LuminousTheme
import com.luminous.browser.ui.theme.Spacing
import com.luminous.browser.ui.theme.ThemeMode
import com.luminous.browser.ui.theme.isDarkTheme
import kotlinx.coroutines.launch
import java.net.URLEncoder

private enum class Overlay { NONE, TABS, BOOKMARKS, HISTORY, PRIVACY, SETTINGS, ABOUT, MORE }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = BrowserDatabase.get(this)
        val preferences = BrowserPreferences(this)
        val blocker = RequestBlocker()
        val initialUrl = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
            ?.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }.orEmpty()
        setContent {
            // Appearance is collected here as well as in the browser so the chosen scheme wraps
            // the consent screen and the tour, not just the browser itself.
            val settings by preferences.settings.collectAsState(initial = BrowserSettings())
            LuminousTheme(themeMode = ThemeMode.fromStored(settings.themeMode)) {
                SystemBarAppearance()
                LuminousBrowser(database, preferences, blocker, initialUrl)
            }
        }
    }
}

/**
 * Keeps the platform bars in step with the active scheme: icons go dark on pearl and light on
 * charcoal, and the bar backgrounds match the canvas so the first frame never flashes.
 */
@Suppress("DEPRECATION")
@Composable
private fun SystemBarAppearance() {
    val view = LocalView.current
    val context = LocalContext.current
    val dark = isDarkTheme()
    val background = MaterialTheme.colorScheme.background
    SideEffect {
        val window = context.findActivity()?.window ?: return@SideEffect
        window.statusBarColor = background.toArgb()
        window.navigationBarColor = background.toArgb()
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

@Composable
private fun LuminousBrowser(
    database: BrowserDatabase,
    preferences: BrowserPreferences,
    blocker: RequestBlocker,
    initialUrl: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by preferences.settings.collectAsState(initial = BrowserSettings())
    val bookmarks by database.dao().bookmarks().collectAsState(initial = emptyList())
    val history by database.dao().history().collectAsState(initial = emptyList())

    // Tab set lives in a ViewModel so it survives configuration changes and process death.
    val session: BrowserViewModel = viewModel()
    val tabState = session.state
    val activeTab = tabState.active

    var address by remember(activeTab.id) { mutableStateOf(activeTab.url.orEmpty()) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var isLoading by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableFloatStateOf(0f) }
    var activeWebView by remember { mutableStateOf<WebView?>(null) }
    var marked by remember { mutableStateOf(false) }
    var showEnginePicker by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf<String?>(null) }
    var showTutorial by remember { mutableStateOf(false) }
    var tutorialStep by remember { mutableIntStateOf(0) }
    val keyboard = LocalSoftwareKeyboardController.current
    val progress by animateFloatAsState(pageProgress, label = "progress")
    val secure = activeTab.url?.startsWith("https://") == true

    // ---- page ownership -------------------------------------------------------------------
    // WebViews are owned here, not by composition: switching tabs attaches/detaches instead of
    // destroying. The store keeps a bounded LRU so several phones' worth of pages do not pile up.
    val pageCallbacks = remember { LatestPageCallbacks() }
    val store = remember {
        TabWebViewStore(
            maxLivePerPool = TabWebViewStore.defaultMaxLive(
                context.resources.configuration.smallestScreenWidthDp
            ),
            onEvicted = { id -> session.onEvicted(id) },
            factory = { tab -> createPageHandle(context, tab, pageCallbacks) }
        )
    }
    DisposableEffect(store) {
        onDispose { store.releaseAll() }
    }

    LaunchedEffect(Unit) {
        session.applyInitialUrl(initialUrl)
        address = session.state.active.url.orEmpty()
    }

    SideEffect {
        pageCallbacks.shouldBlock = { url ->
            blocker.shouldBlock(url, settings.adBlocking, settings.trackerBlocking)
        }
        pageCallbacks.onPageStarted = { id ->
            session.onPageStarted(id)
            if (id == session.state.activeId) isLoading = true
        }
        pageCallbacks.onProgress = { id, value ->
            if (id == session.state.activeId) pageProgress = value / 100f
        }
        pageCallbacks.onPageFinished = { info ->
            session.onPageFinished(info.tabId, info.url, info.title, info.canGoBack, info.canGoForward)
            val finished = session.state.tabById(info.tabId)
            val privateTab = finished?.privateTab == true
            // A page Luminous served because it blocked the navigation is not a visited page:
            // an ad domain must never appear in the user's history.
            if (HistoryPolicy.shouldRecord(info.url, privateTab, info.wasBlockedPage)) {
                scope.launch {
                    database.dao().addHistory(
                        HistoryEntry(url = info.url, title = info.title.ifBlank { info.url })
                    )
                }
            }
            if (info.tabId == session.state.activeId) {
                address = info.url
                isLoading = false
            }
        }
        pageCallbacks.onHistoryChanged = { id, url, title, canBack, canForward ->
            session.onHistoryChanged(id, url, title, canBack, canForward)
        }
        pageCallbacks.onExternal = { uri ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        }
    }

    LaunchedEffect(activeTab.url, activeTab.id) {
        marked = activeTab.url?.let { url ->
            runCatching { database.dao().isBookmarked(url) }.getOrDefault(false)
        } ?: false
    }

    /**
     * Crossing the private boundary destroys the pool being left and clears the shared cookie jar,
     * exactly as the previous single-WebView implementation did. A private page can therefore never
     * be reattached after private mode ends. This is still not cookie isolation, and is not
     * described as such.
     */
    fun applyModeChangeIfNeeded(targetPrivate: Boolean) {
        val current = session.state.active.privateTab
        if (current == targetPrivate) return
        store.releasePool(current)
        activeWebView = null
        CookieManager.getInstance().setAcceptCookie(!targetPrivate)
        CookieManager.getInstance().removeAllCookies(null)
        WebStorage.getInstance().deleteAllData()
    }

    fun openAddress(
        value: String,
        newTab: Boolean = false,
        privateMode: Boolean = activeTab.privateTab
    ) {
        val query = value.trim()
        if (query.isEmpty()) return
        val target = resolveUrl(query, settings.searchEngine)
        if (newTab) {
            applyModeChangeIfNeeded(privateMode)
            session.addTab(privateTab = privateMode, url = target)
        } else {
            session.navigateActive(target)
        }
        address = target
        overlay = Overlay.NONE
        keyboard?.hide()
    }

    fun addTab(privateMode: Boolean = false) {
        applyModeChangeIfNeeded(privateMode)
        session.addTab(privateTab = privateMode)
        address = ""
        overlay = Overlay.NONE
    }

    fun switchTo(tab: BrowserTab) {
        applyModeChangeIfNeeded(tab.privateTab)
        session.activate(tab.id)
        address = tab.url.orEmpty()
        overlay = Overlay.NONE
    }

    fun closeTab(tab: BrowserTab) {
        val after = session.state.close(tab.id)
        applyModeChangeIfNeeded(after.active.privateTab)
        store.release(tab.id, tab.privateTab)
        session.closeTab(tab.id)
        address = after.active.url.orEmpty()
        isLoading = false
        pageProgress = 0f
    }

    fun toggleBookmark() {
        val url = activeTab.url ?: return
        scope.launch {
            if (marked) {
                database.dao().deleteBookmark(url)
            } else {
                database.dao().saveBookmark(Bookmark(url, activeTab.title.ifBlank { url }))
            }
            marked = !marked
        }
    }

    fun clearBrowsingData() {
        scope.launch {
            database.dao().clearHistory()
            CookieManager.getInstance().removeAllCookies(null)
            WebStorage.getInstance().deleteAllData()
            Toast.makeText(context, "Browsing data cleared", Toast.LENGTH_SHORT).show()
        }
    }

    fun finishTutorial() {
        showTutorial = false
        tutorialStep = 0
        scope.launch { preferences.setTutorialCompleted(true) }
    }

    BackHandler(
        enabled = settings.consentAccepted &&
            (showTutorial || overlay != Overlay.NONE || activeTab.canGoBack || !activeTab.showsStartPage)
    ) {
        when {
            showTutorial -> { showTutorial = false; tutorialStep = 0 }
            overlay != Overlay.NONE -> overlay = Overlay.NONE
            activeTab.canGoBack -> activeWebView?.goBack()
            else -> { session.navigateActive(null); address = "" }
        }
    }

    if (!settings.consentAccepted) {
        ConsentScreen(onContinue = {
            scope.launch { preferences.setConsentAccepted(true) }
            if (!settings.tutorialCompleted) showTutorial = true
        })
    } else if (showTutorial) {
        TutorialScreen(
            step = tutorialStep,
            onNext = { if (tutorialStep < 3) tutorialStep += 1 else finishTutorial() },
            onSkip = { finishTutorial() }
        )
    } else {
        Box(Modifier.fillMaxSize().background(Ink).statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
                BrowserTopBar(
                    address = address,
                    onAddressChange = { address = it },
                    onSubmit = { openAddress(address) },
                    onClear = { address = "" },
                    secure = secure,
                    privateMode = activeTab.privateTab,
                    showsStartPage = activeTab.showsStartPage,
                    marked = marked,
                    onBookmarkToggle = { toggleBookmark() },
                    tabCount = tabState.tabs.size,
                    onTabs = { overlay = Overlay.TABS },
                    onPrivacy = { overlay = Overlay.PRIVACY },
                    onMenu = { overlay = Overlay.MORE },
                    loading = isLoading,
                    progress = progress
                )

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (activeTab.showsStartPage) {
                        HomeScreen(
                            privateMode = activeTab.privateTab,
                            engineLabel = engineLabel(settings.searchEngine),
                            bookmarkCount = bookmarks.size,
                            historyCount = history.size,
                            onSearch = { openAddress(it) },
                            onEngine = { showEnginePicker = true },
                            onBookmarks = { overlay = Overlay.BOOKMARKS },
                            onHistory = { overlay = Overlay.HISTORY }
                        )
                    } else {
                        TabWebViewHost(
                            store = store,
                            tab = activeTab,
                            desktopMode = settings.desktopMode,
                            onActiveWebView = { activeWebView = it }
                        )
                        if (findText != null) {
                            FindBar(
                                value = findText!!,
                                onValueChange = { findText = it },
                                onFind = { activeWebView?.findAllAsync(it) },
                                onClose = { activeWebView?.clearMatches(); findText = null },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(Spacing.md)
                            )
                        }
                    }
                }

                if (!activeTab.showsStartPage) {
                    BrowserBottomBar(
                        canGoBack = activeTab.canGoBack,
                        canGoForward = activeTab.canGoForward,
                        loading = isLoading,
                        onBack = { activeWebView?.goBack() },
                        onForward = { activeWebView?.goForward() },
                        onReloadStop = {
                            if (isLoading) activeWebView?.stopLoading() else activeWebView?.reload()
                        },
                        onHome = {
                            session.navigateActive(null)
                            address = ""
                        },
                        onShare = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, activeTab.url.orEmpty())
                            }
                            context.startActivity(Intent.createChooser(share, "Share page"))
                        }
                    )
                }
            }

            if (showEnginePicker) {
                EnginePickerDialog(
                    current = settings.searchEngine,
                    onSelect = { engine -> scope.launch { preferences.setSearchEngine(engine) } },
                    onDismiss = { showEnginePicker = false }
                )
            }

            when (overlay) {
                Overlay.TABS -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "Tabs",
                    subtitle = "${tabState.tabs.size} open"
                ) {
                    TabSwitcherContent(
                        tabs = tabState.tabs,
                        activeId = tabState.activeId,
                        onOpen = { switchTo(it) },
                        onClose = { closeTab(it) },
                        onNewTab = { addTab(false) },
                        onNewPrivateTab = { addTab(true) }
                    )
                }

                Overlay.BOOKMARKS -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "Bookmarks",
                    subtitle = "${bookmarks.size} saved pages"
                ) {
                    BookmarksContent(
                        bookmarks = bookmarks,
                        onOpen = { openAddress(it) },
                        onRemove = { url -> scope.launch { database.dao().deleteBookmark(url) } }
                    )
                }

                Overlay.HISTORY -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "History",
                    subtitle = "Pages visited in normal tabs"
                ) {
                    HistoryContent(
                        history = history,
                        onOpen = { openAddress(it) },
                        onClear = { scope.launch { database.dao().clearHistory() } }
                    )
                }

                Overlay.PRIVACY -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "Privacy protection"
                ) {
                    PrivacyContent(
                        adsBlocked = blocker.adsBlocked,
                        trackersBlocked = blocker.trackersBlocked,
                        adBlocking = settings.adBlocking,
                        trackerBlocking = settings.trackerBlocking,
                        secure = secure,
                        onAdBlocking = { scope.launch { preferences.setAdBlocking(it) } },
                        onTrackerBlocking = { scope.launch { preferences.setTrackerBlocking(it) } },
                        onClearData = { clearBrowsingData() }
                    )
                }

                Overlay.SETTINGS -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "Settings"
                ) {
                    SettingsContent(
                        settings = settings,
                        themeMode = ThemeMode.fromStored(settings.themeMode),
                        bookmarkCount = bookmarks.size,
                        historyCount = history.size,
                        onThemeMode = { mode -> scope.launch { preferences.setThemeMode(mode.stored) } },
                        onAdBlocking = { scope.launch { preferences.setAdBlocking(it) } },
                        onTrackerBlocking = { scope.launch { preferences.setTrackerBlocking(it) } },
                        onDesktopMode = { enabled ->
                            scope.launch { preferences.setDesktopMode(enabled) }
                            activeWebView?.let { view ->
                                view.settings.userAgentString = if (enabled) {
                                    DESKTOP_USER_AGENT
                                } else {
                                    android.webkit.WebSettings.getDefaultUserAgent(context)
                                }
                                view.reload()
                            }
                        },
                        onSearchEngine = { showEnginePicker = true },
                        onBookmarks = { overlay = Overlay.BOOKMARKS },
                        onHistory = { overlay = Overlay.HISTORY },
                        onClearData = { clearBrowsingData() }
                    )
                }

                Overlay.MORE -> LuminousSheet(onDismiss = { overlay = Overlay.NONE }, title = "Menu") {
                    MoreContent(
                        onBookmarks = { overlay = Overlay.BOOKMARKS },
                        onHistory = { overlay = Overlay.HISTORY },
                        onFind = {
                            overlay = Overlay.NONE
                            findText = ""
                        },
                        onCopy = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("URL", activeTab.url.orEmpty()))
                            Toast.makeText(context, "Address copied", Toast.LENGTH_SHORT).show()
                            overlay = Overlay.NONE
                        },
                        onSettings = { overlay = Overlay.SETTINGS },
                        onTour = {
                            overlay = Overlay.NONE
                            tutorialStep = 0
                            showTutorial = true
                        },
                        onAbout = { overlay = Overlay.ABOUT }
                    )
                }

                Overlay.ABOUT -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "About Luminous"
                ) {
                    AboutContent(onTour = {
                        overlay = Overlay.NONE
                        tutorialStep = 0
                        showTutorial = true
                    })
                }

                Overlay.NONE -> Unit
            }
        }
    }
}

/**
 * Turns whatever the user typed into something the WebView can load.
 *
 * Rules, in order:
 *  1. `http://` / `https://` is already an address.
 *  2. Any other scheme (`ftp:`, `mailto:`, `intent:`, `javascript:`, `data:`, `file:`) is treated as
 *     a search. Without this, `ftp://example.com` became `https://ftp://example.com`.
 *     The scheme pattern excludes dots so `example.com:8080` stays a host:port address.
 *  3. Dot-and-no-space input is treated as a hostname.
 *  4. Everything else is a search for the selected engine.
 */
internal fun resolveUrl(input: String, engine: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""
    val hasSafeWebScheme = trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    if (hasSafeWebScheme) return trimmed
    if (NON_WEB_SCHEME.containsMatchIn(trimmed)) return searchUrl(trimmed, engine)
    val hasHostShape = trimmed.contains('.') && !trimmed.contains(' ')
    if (hasHostShape) return "https://$trimmed"
    return searchUrl(trimmed, engine)
}

private fun searchUrl(query: String, engine: String): String {
    val encoded = URLEncoder.encode(query, "UTF-8")
    return when (engine) {
        "Google" -> "https://www.google.com/search?q=$encoded"
        "Bing" -> "https://www.bing.com/search?q=$encoded"
        "Brave Search" -> "https://search.brave.com/search?q=$encoded"
        else -> "https://duckduckgo.com/?q=$encoded"
    }
}

/** A leading `scheme:` that is not a host:port. Dots are excluded on purpose. */
private val NON_WEB_SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+\\-]*:")

private fun engineLabel(engine: String) = when (engine) {
    "DuckDuckGo" -> "DuckDuckGo"
    "Brave Search" -> "Brave"
    else -> engine
}
