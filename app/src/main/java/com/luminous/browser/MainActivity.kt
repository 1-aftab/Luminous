package com.luminous.browser

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import com.luminous.browser.privacy.DnsProvider
import com.luminous.browser.privacy.DnsVpnService
import com.luminous.browser.privacy.HistoryPolicy
import com.luminous.browser.privacy.RequestBlocker
import com.luminous.browser.ui.browser.DESKTOP_USER_AGENT
import com.luminous.browser.ui.browser.LatestPageCallbacks
import com.luminous.browser.ui.browser.TabWebViewHost
import com.luminous.browser.ui.browser.TabWebViewStore
import com.luminous.browser.ui.browser.createPageHandle
import com.luminous.browser.ui.components.LuminousSheet
import com.luminous.browser.ui.screens.BookmarksContent
import com.luminous.browser.ui.screens.BrowserBottomDock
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
    private var preferencesLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Keep Android's launch screen visible until saved consent and appearance have been read.
        // Otherwise the default white/unaccepted state is briefly rendered on every cold start.
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { !preferencesLoaded }

        val database = BrowserDatabase.get(this)
        val preferences = BrowserPreferences(this)
        val blocker = RequestBlocker(applicationContext)
        val initialUrl = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
            ?.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }.orEmpty()
        setContent {
            var settings by remember { mutableStateOf<BrowserSettings?>(null) }
            LaunchedEffect(preferences) {
                preferences.settings.collect { settings = it }
            }
            // Release the launch screen only after the saved state has been composed, so the first
            // app frame already has the correct theme and consent screen.
            SideEffect { preferencesLoaded = settings != null }

            val loadedSettings = settings
            if (loadedSettings == null) {
                LuminousTheme(themeMode = ThemeMode.WHITE) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                }
            } else {
                LuminousTheme(themeMode = ThemeMode.fromStored(loadedSettings.themeMode)) {
                    SystemBarAppearance()
                    LuminousBrowser(database, preferences, blocker, initialUrl, loadedSettings)
                }
            }
        }
    }
}

/**
 * Keeps the platform bars in step with the active scheme: icon contrast follows the selected
 * black or white theme, and bar backgrounds match the canvas.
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
    initialUrl: String,
    initialSettings: BrowserSettings
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by preferences.settings.collectAsState(initial = initialSettings)
    var pendingDnsVpnConsent by remember { mutableStateOf(false) }
    val dnsVpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (pendingDnsVpnConsent) {
            pendingDnsVpnConsent = false
            if (result.resultCode == Activity.RESULT_OK) {
                scope.launch { preferences.setDnsVpnEnabled(true) }
            } else {
                Toast.makeText(context, "DNS VPN permission was not granted", Toast.LENGTH_SHORT).show()
            }
        }
    }
    LaunchedEffect(settings.dnsVpnEnabled, settings.dnsProvider) {
        if (settings.dnsVpnEnabled) {
            val serviceIntent = Intent(context, DnsVpnService::class.java)
                .setAction(DnsVpnService.ACTION_START)
                .putExtra(DnsVpnService.EXTRA_PROVIDER, settings.dnsProvider)
            runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
                .onFailure {
                    scope.launch { preferences.setDnsVpnEnabled(false) }
                    Toast.makeText(context, "Could not start Luminous DNS", Toast.LENGTH_LONG).show()
                }
        } else {
            context.stopService(Intent(context, DnsVpnService::class.java))
        }
    }
    LaunchedEffect(blocker, settings.consentAccepted) {
        if (settings.consentAccepted) blocker.initializeAndUpdate()
    }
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
        pageCallbacks.blackTheme = settings.themeMode.equals("Black", ignoreCase = true) ||
            settings.themeMode.equals("Dark", ignoreCase = true)
        pageCallbacks.shouldBlock = { url, sourceUrl, isMainFrame, accept, destination ->
            blocker.shouldBlock(
                url = url,
                sourceUrl = sourceUrl,
                isMainFrame = isMainFrame,
                accept = accept,
                destination = destination,
                adsEnabled = settings.adBlocking,
                trackersEnabled = settings.trackerBlocking
            )
        }
        pageCallbacks.cosmeticCssFor = blocker::cosmeticCssFor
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


    BackHandler(
        enabled = settings.consentAccepted &&
            (overlay != Overlay.NONE || activeTab.canGoBack || !activeTab.showsStartPage)
    ) {
        when {
            overlay != Overlay.NONE -> overlay = Overlay.NONE
            activeTab.canGoBack -> activeWebView?.goBack()
            else -> { session.navigateActive(null); address = "" }
        }
    }


    if (!settings.consentAccepted) {
        ConsentScreen(onContinue = { scope.launch { preferences.setConsentAccepted(true) } })
    } else {
        Box(Modifier.fillMaxSize().background(Ink).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (activeTab.showsStartPage) {
                        HomeScreen(privateMode = activeTab.privateTab)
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
                                modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.md)
                            )
                        }
                    }
                }
                BrowserBottomDock(
                    address = address,
                    onAddressChange = { address = it },
                    onSubmit = { openAddress(address) },
                    onClear = { address = "" },
                    secure = secure,
                    privateMode = activeTab.privateTab,
                    tabCount = tabState.tabs.size,
                    loading = isLoading,
                    progress = progress,
                    onSettings = { overlay = Overlay.SETTINGS },
                    onPrivacy = { overlay = Overlay.PRIVACY },
                    onTabs = { overlay = Overlay.TABS },
                    onMore = { overlay = Overlay.MORE }
                )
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
                        dnsProvider = DnsProvider.fromId(settings.dnsProvider),
                        dnsVpnEnabled = settings.dnsVpnEnabled,
                        bookmarkCount = bookmarks.size,
                        historyCount = history.size,
                        onThemeMode = { mode -> scope.launch { preferences.setThemeMode(mode.stored) } },
                        onDnsProvider = { provider -> scope.launch { preferences.setDnsProvider(provider.id) } },
                        onDnsVpnEnabled = { enabled ->
                            if (!enabled) {
                                scope.launch { preferences.setDnsVpnEnabled(false) }
                            } else {
                                val prepareIntent = VpnService.prepare(context)
                                if (prepareIntent == null) {
                                    scope.launch { preferences.setDnsVpnEnabled(true) }
                                } else {
                                    pendingDnsVpnConsent = true
                                    dnsVpnPermissionLauncher.launch(prepareIntent)
                                }
                            }
                        },
                        onOpenDnsSettings = {
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                Intent("android.settings.PRIVATE_DNS_SETTINGS")
                            } else {
                                Intent(Settings.ACTION_WIRELESS_SETTINGS)
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure { Toast.makeText(context, "Open Android Network settings to configure Private DNS", Toast.LENGTH_LONG).show() }
                        },
                        onCopyDnsHostname = {
                            val provider = DnsProvider.fromId(settings.dnsProvider)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Private DNS hostname", provider.hostname))
                            Toast.makeText(context, "${provider.hostname} copied", Toast.LENGTH_SHORT).show()
                        },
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
                        marked = marked,
                        hasCurrentPage = activeTab.url != null,
                        onBookmarkToggle = { toggleBookmark(); overlay = Overlay.NONE },
                        canGoBack = activeTab.canGoBack,
                        canGoForward = activeTab.canGoForward,
                        loading = isLoading,
                        onBack = { overlay = Overlay.NONE; activeWebView?.goBack() },
                        onForward = { overlay = Overlay.NONE; activeWebView?.goForward() },
                        onReloadStop = { overlay = Overlay.NONE; if (isLoading) activeWebView?.stopLoading() else activeWebView?.reload() },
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
                        onAbout = { overlay = Overlay.ABOUT }
                    )
                }

                Overlay.ABOUT -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "About Luminous"
                ) {
                    AboutContent()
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
