package com.luminous.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luminous.browser.data.Bookmark
import com.luminous.browser.data.BrowserDatabase
import com.luminous.browser.data.BrowserPreferences
import com.luminous.browser.data.BrowserSettings
import com.luminous.browser.data.HistoryEntry
import com.luminous.browser.privacy.BlockingCounts
import com.luminous.browser.privacy.BlockingStatsViewModel
import com.luminous.browser.privacy.HistoryPolicy
import com.luminous.browser.privacy.RequestBlocker
import com.luminous.browser.ui.browser.DESKTOP_USER_AGENT
import com.luminous.browser.ui.browser.LatestPageCallbacks
import com.luminous.browser.ui.browser.TabWebViewHost
import com.luminous.browser.ui.browser.TabWebViewStore
import com.luminous.browser.ui.browser.createPageHandle
import com.luminous.browser.ui.components.ActionPill
import com.luminous.browser.ui.components.BrandMark
import com.luminous.browser.ui.components.EmptyState
import com.luminous.browser.ui.components.IconAction
import com.luminous.browser.ui.components.ListRow
import com.luminous.browser.ui.components.LuminousSheet
import com.luminous.browser.ui.components.StatTile
import com.luminous.browser.ui.components.SwitchRow
import com.luminous.browser.ui.tabs.BrowserTab
import com.luminous.browser.ui.tabs.BrowserViewModel
import com.luminous.browser.ui.theme.Amber
import com.luminous.browser.ui.theme.Ink
import com.luminous.browser.ui.theme.Line
import com.luminous.browser.ui.theme.LuminousTheme
import com.luminous.browser.ui.theme.Muted
import com.luminous.browser.ui.theme.Panel
import com.luminous.browser.ui.theme.Paper
import com.luminous.browser.ui.theme.Raised
import com.luminous.browser.ui.theme.Shield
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
            LuminousTheme {
                LuminousBrowser(database, preferences, blocker, initialUrl)
            }
        }
    }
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

    // Blocking statistics live in their own ViewModel: rotation keeps the numbers, process death
    // ends them (nothing is persisted), and Compose observes them, so the sheet stays live.
    val stats = viewModel<BlockingStatsViewModel>().stats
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
        // Classification is pure; the matcher never touches statistics.
        pageCallbacks.classify = { url, _ ->
            blocker.classify(url, settings.adBlocking, settings.trackerBlocking)
        }
        // The only place a statistic is recorded, and only for outcomes that were actually blocked.
        pageCallbacks.onBlockedRequest = { category, kind, privateTab ->
            stats.record(category, kind, inPrivateTab = privateTab)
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
        // Private statistics must not outlive private browsing: the bucket is discarded, never
        // merged into the normal one.
        if (current) stats.clearPrivate()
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
                Column(Modifier.fillMaxWidth().background(Ink)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandMark(Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier.weight(1f).height(47.dp).clip(RoundedCornerShape(16.dp))
                                .background(Panel).border(1.dp, Line, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                Modifier.fillMaxSize().padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (activeTab.url?.startsWith("https://") == true) {
                                    Icon(Icons.Default.Lock, null, tint = Shield, modifier = Modifier.size(15.dp))
                                } else {
                                    Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                BasicTextField(
                                    value = address,
                                    onValueChange = { address = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    textStyle = TextStyle(color = Paper, fontSize = 14.sp),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Go
                                    ),
                                    keyboardActions = KeyboardActions(onGo = { openAddress(address) }),
                                    decorationBox = { inner ->
                                        if (address.isEmpty()) {
                                            Text("Search or enter address", color = Muted, fontSize = 14.sp, maxLines = 1)
                                        }
                                        inner()
                                    }
                                )
                                if (address.isNotEmpty()) {
                                    IconAction(Icons.Default.Close, "Clear address") { address = "" }
                                } else if (!activeTab.showsStartPage) {
                                    IconAction(
                                        if (marked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        "Bookmark page",
                                        tint = if (marked) Amber else Muted
                                    ) {
                                        val url = activeTab.url ?: return@IconAction
                                        scope.launch {
                                            if (marked) {
                                                database.dao().deleteBookmark(url)
                                            } else {
                                                database.dao().saveBookmark(
                                                    Bookmark(url, activeTab.title.ifBlank { url })
                                                )
                                            }
                                            marked = !marked
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        IconAction(Icons.Default.Shield, "Privacy protection", tint = Amber) {
                            overlay = Overlay.PRIVACY
                        }
                        Box {
                            IconAction(Icons.Default.Tab, "Tabs: ${tabState.tabs.size}") {
                                overlay = Overlay.TABS
                            }
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 1.dp).size(13.dp)
                                    .clip(CircleShape).background(Amber),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(tabState.tabs.size.toString(), fontSize = 8.sp, color = Ink, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconAction(Icons.Default.MoreVert, "Menu") { overlay = Overlay.MORE }
                    }
                    AnimatedVisibility(isLoading) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(2.dp),
                            color = Amber,
                            trackColor = Ink
                        )
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (activeTab.showsStartPage) {
                        HomeScreen(
                            onSearch = { openAddress(it) },
                            onEngine = { showEnginePicker = true },
                            engine = settings.searchEngine,
                            onBookmarkScreen = { overlay = Overlay.BOOKMARKS },
                            onHistoryScreen = { overlay = Overlay.HISTORY },
                            privateMode = activeTab.privateTab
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
                                findText!!,
                                { findText = it },
                                { activeWebView?.findAllAsync(it) },
                                { activeWebView?.clearMatches(); findText = null }
                            )
                        }
                    }
                }

                if (!activeTab.showsStartPage) {
                    Row(
                        Modifier.fillMaxWidth().height(54.dp).background(Panel).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconAction(Icons.Default.ArrowBack, "Back", enabled = activeTab.canGoBack) {
                            activeWebView?.goBack()
                        }
                        IconAction(Icons.Default.ArrowForward, "Forward", enabled = activeTab.canGoForward) {
                            activeWebView?.goForward()
                        }
                        IconAction(
                            if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                            if (isLoading) "Stop loading" else "Reload"
                        ) {
                            if (isLoading) activeWebView?.stopLoading() else activeWebView?.reload()
                        }
                        IconAction(Icons.Default.Home, "Home") {
                            session.navigateActive(null)
                            address = ""
                        }
                        IconAction(Icons.Default.Share, "Share page") {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, activeTab.url.orEmpty())
                            }
                            context.startActivity(Intent.createChooser(share, "Share page"))
                        }
                    }
                }
            }

            if (showEnginePicker) {
                AlertDialog(
                    onDismissRequest = { showEnginePicker = false },
                    containerColor = Panel,
                    title = { Text("Search engine", color = Paper) },
                    text = {
                        Column {
                            listOf("DuckDuckGo", "Google", "Bing", "Brave Search").forEach { engine ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            scope.launch { preferences.setSearchEngine(engine) }
                                            showEnginePicker = false
                                        }
                                        .padding(vertical = 13.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(engine, color = Paper, modifier = Modifier.weight(1f))
                                    if (settings.searchEngine == engine) Icon(Icons.Default.Check, null, tint = Amber)
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showEnginePicker = false }) { Text("Done") } }
                )
            }

            when (overlay) {
                Overlay.TABS -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "Tabs · ${tabState.tabs.size}"
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionPill("New tab", Icons.Default.Add, Modifier.weight(1f)) { addTab(false) }
                        ActionPill("Private", Icons.Default.VisibilityOff, Modifier.weight(1f)) { addTab(true) }
                    }
                    Spacer(Modifier.height(14.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 440.dp)
                    ) {
                        items(tabState.tabs, key = { it.id }) { tab ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(if (tab.id == tabState.activeId) Raised else Panel)
                                    .clickable { switchTo(tab) }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (tab.privateTab) Icons.Default.VisibilityOff else Icons.Default.Public,
                                    null,
                                    tint = if (tab.privateTab) Amber else Muted,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        tab.title.ifBlank { "New tab" },
                                        color = Paper,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        tabDetail(tab),
                                        color = Muted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconAction(Icons.Default.Close, "Close tab") { closeTab(tab) }
                            }
                        }
                    }
                }

                Overlay.BOOKMARKS -> LuminousSheet(onDismiss = { overlay = Overlay.NONE }, title = "Bookmarks") {
                    if (bookmarks.isEmpty()) EmptyState("Your saved pages appear here.")
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightIn(max = 500.dp)
                    ) {
                        items(bookmarks, key = { it.url }) { item ->
                            ListRow(
                                item.title,
                                item.url,
                                Icons.Default.Bookmark,
                                onClick = { openAddress(item.url) },
                                trailing = {
                                    IconAction(Icons.Default.DeleteOutline, "Remove bookmark") {
                                        scope.launch { database.dao().deleteBookmark(item.url) }
                                    }
                                }
                            )
                        }
                    }
                }

                Overlay.HISTORY -> LuminousSheet(onDismiss = { overlay = Overlay.NONE }, title = "Recent history") {
                    if (history.isEmpty()) {
                        EmptyState("Pages you visit will appear here. Private tabs are never recorded.")
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightIn(max = 500.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            ListRow(item.title, item.url, Icons.Default.History, onClick = { openAddress(item.url) })
                        }
                    }
                    TextButton(onClick = { scope.launch { database.dao().clearHistory() } }) {
                        Text("Clear browsing history", color = Amber)
                    }
                }

                Overlay.PRIVACY -> LuminousSheet(
                    onDismiss = { overlay = Overlay.NONE },
                    title = "Privacy protection"
                ) {
                    Text("Protection runs locally on this device.", color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    SwitchRow("Block ads", "Block requests to known ad domains", settings.adBlocking) {
                        scope.launch { preferences.setAdBlocking(it) }
                    }
                    SwitchRow("Block trackers", "Block known analytics and tracking hosts", settings.trackerBlocking) {
                        scope.launch { preferences.setTrackerBlocking(it) }
                    }
                    Spacer(Modifier.height(10.dp))
                    val privateMode = activeTab.privateTab
                    // Observing a StateFlow: the tiles update themselves as requests are blocked,
                    // instead of showing whatever the count happened to be when this opened.
                    val counts by stats.forMode(privateMode).collectAsState(initial = BlockingCounts.EMPTY)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Raised).padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                if (privateMode) "Blocked this session · private" else "Blocked this session",
                                color = Paper,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                if (privateMode) {
                                    "Private counts only, cleared when private browsing ends"
                                } else {
                                    "Intercepted on this device since Luminous started"
                                },
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile("Ads", counts.ads.toString(), Modifier.weight(1f))
                        StatTile("Trackers", counts.trackers.toString(), Modifier.weight(1f))
                    }
                    Text(
                        "${counts.subresources} requests blocked · ${counts.navigations} page loads stopped",
                        color = Muted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    TextButton(onClick = { stats.resetSession() }) {
                        Text("Reset session counts", color = Amber, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Ruleset is a small built-in starter list; it is not automatically updated. " +
                            "Some ads or trackers may not be blocked.",
                        color = Muted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                    if (activeTab.url?.startsWith("https://") == true) {
                        Text("\nSecure connection · HTTPS", color = Shield, fontSize = 12.sp)
                    }
                }

                Overlay.SETTINGS -> LuminousSheet(onDismiss = { overlay = Overlay.NONE }, title = "Settings") {
                    Text("PRIVACY", color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    SwitchRow("Ad blocking", "Filter known ad requests on device", settings.adBlocking) {
                        scope.launch { preferences.setAdBlocking(it) }
                    }
                    SwitchRow("Tracker protection", "Filter known analytics requests", settings.trackerBlocking) {
                        scope.launch { preferences.setTrackerBlocking(it) }
                    }
                    SwitchRow("Desktop site", "Use a desktop browser identity", settings.desktopMode) { enabled ->
                        scope.launch { preferences.setDesktopMode(enabled) }
                        activeWebView?.let { view ->
                            view.settings.userAgentString = if (enabled) {
                                DESKTOP_USER_AGENT
                            } else {
                                android.webkit.WebSettings.getDefaultUserAgent(context)
                            }
                            view.reload()
                        }
                    }
                    Text(
                        "BROWSER",
                        color = Amber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                    )
                    ListRow("Search engine", settings.searchEngine, Icons.Default.Search, onClick = { showEnginePicker = true })
                    ListRow("Bookmarks", "${bookmarks.size} saved pages", Icons.Default.Bookmark, onClick = { overlay = Overlay.BOOKMARKS })
                    ListRow("Browsing history", "${history.size} recent pages", Icons.Default.History, onClick = { overlay = Overlay.HISTORY })
                    Text(
                        "VPN",
                        color = Amber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                    )
                    Text(
                        "VPN provider required. Luminous does not include VPN servers or claim to create an encrypted tunnel.",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                    TextButton(onClick = {
                        scope.launch {
                            database.dao().clearHistory()
                            CookieManager.getInstance().removeAllCookies(null)
                            WebStorage.getInstance().deleteAllData()
                            stats.resetSession()
                            Toast.makeText(context, "Browsing data cleared", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Text("Clear browsing data", color = Amber)
                    }
                }

                Overlay.MORE -> LuminousSheet(onDismiss = { overlay = Overlay.NONE }, title = "Browser") {
                    ListRow("Bookmarks", "Saved pages", Icons.Default.Bookmark, onClick = { overlay = Overlay.BOOKMARKS })
                    ListRow("History", "Recently visited", Icons.Default.History, onClick = { overlay = Overlay.HISTORY })
                    ListRow("Find in page", "Search this website", Icons.Default.FindInPage, onClick = {
                        overlay = Overlay.NONE
                        findText = ""
                    })
                    ListRow("Copy address", "Copy current page URL", Icons.Default.ContentCopy, onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("URL", activeTab.url.orEmpty()))
                        Toast.makeText(context, "Address copied", Toast.LENGTH_SHORT).show()
                        overlay = Overlay.NONE
                    })
                    ListRow("Settings", "Privacy and browser preferences", Icons.Default.Settings, onClick = { overlay = Overlay.SETTINGS })
                    ListRow("How to use Luminous", "A short interactive tour", Icons.Default.HelpOutline, onClick = {
                        overlay = Overlay.NONE
                        tutorialStep = 0
                        showTutorial = true
                    })
                    ListRow("About Luminous", "What this browser does and does not do", Icons.Default.Info, onClick = { overlay = Overlay.ABOUT })
                }

                Overlay.ABOUT -> LuminousSheet(onDismiss = { overlay = Overlay.NONE }, title = "About Luminous") {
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

/** One line of reassurance under a tab's title: whether the page is still in memory. */
private fun tabDetail(tab: BrowserTab): String = when {
    tab.privateTab && !tab.loaded -> "Private tab · reloads when opened"
    tab.privateTab -> "Private tab"
    tab.showsStartPage -> "Start page"
    !tab.loaded -> "${tab.url} · reloads when opened"
    else -> tab.url.orEmpty()
}

@Composable
private fun HomeScreen(
    onSearch: (String) -> Unit,
    onEngine: () -> Unit,
    engine: String,
    onBookmarkScreen: () -> Unit,
    onHistoryScreen: () -> Unit,
    privateMode: Boolean
) {
    var query by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 25.dp)
    ) {
        Spacer(Modifier.height(30.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Text("LUMINOUS", color = Paper, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.1.sp)
            Spacer(Modifier.weight(1f))
            Text(if (privateMode) "PRIVATE" else "BROWSER", color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp)
        }
        Spacer(Modifier.height(66.dp))
        Text(if (privateMode) "PRIVATE SESSION" else "A QUIETER START", color = Amber, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
        Spacer(Modifier.height(13.dp))
        Text(
            if (privateMode) "A little room\nto explore." else "The web,\nwithout the noise.",
            color = Paper,
            fontSize = 37.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-1.1).sp
        )
        Spacer(Modifier.height(13.dp))
        Text(
            if (privateMode) {
                "This tab is kept out of your local history."
            } else {
                "No feed to catch up on. Just a place to go where you meant to."
            },
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            modifier = Modifier.widthIn(max = 300.dp)
        )
        Spacer(Modifier.height(34.dp))
        Row(
            Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(14.dp)).background(Panel)
                .border(1.dp, Line, RoundedCornerShape(14.dp)).padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = Amber, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = TextStyle(color = Paper, fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query); keyboard?.hide() }),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Search or enter address", color = Muted, fontSize = 14.sp)
                    inner()
                }
            )
            if (query.isNotEmpty()) {
                IconAction(Icons.Default.ArrowForward, "Search") { onSearch(query); keyboard?.hide() }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 11.dp, bottom = 34.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SEARCH WITH", color = Muted, fontSize = 9.sp, letterSpacing = 1.6.sp)
            Spacer(Modifier.width(10.dp))
            Text(engineLabel(engine), color = Paper, fontSize = 12.sp, modifier = Modifier.clickable { onEngine() })
            Icon(Icons.Default.ExpandMore, null, tint = Amber, modifier = Modifier.size(17.dp).clickable { onEngine() })
            Spacer(Modifier.weight(1f))
            Text("CHANGE", color = Amber, fontSize = 9.sp, letterSpacing = 1.3.sp, modifier = Modifier.clickable { onEngine() })
        }
        HorizontalDivider(color = Line, thickness = 1.dp)
        Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("YOUR LIBRARY", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.8.sp)
            Spacer(Modifier.weight(1f))
            Text("ON THIS DEVICE", color = Muted.copy(alpha = .7f), fontSize = 9.sp, letterSpacing = 1.sp)
        }
        HomeLibraryRow("Saved pages", "Bookmarks and collections", Icons.Default.BookmarkBorder, onBookmarkScreen)
        HorizontalDivider(color = Line.copy(alpha = .65f), thickness = 1.dp)
        HomeLibraryRow("Recently visited", "Your non-private history", Icons.Default.History, onHistoryScreen)
        Spacer(Modifier.height(38.dp))
        Text("No feed  ·  No account  ·  No Luminous analytics", color = Muted.copy(alpha = .72f), fontSize = 10.sp, letterSpacing = .2.sp)
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun HomeLibraryRow(
    title: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Amber, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(detail, color = Muted, fontSize = 11.sp)
        }
        Icon(Icons.Default.ArrowForward, null, tint = Muted, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun FindBar(value: String, onValue: (String) -> Unit, onFind: (String) -> Unit, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().wrapContentWidth(Alignment.End).padding(10.dp).clip(RoundedCornerShape(14.dp))
            .background(Panel).border(1.dp, Line, RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value,
            onValue,
            Modifier.widthIn(min = 100.dp, max = 200.dp),
            singleLine = true,
            textStyle = TextStyle(color = Paper, fontSize = 13.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onFind(value) }),
            decorationBox = { inner -> if (value.isEmpty()) Text("Find in page", color = Muted); inner() }
        )
        IconAction(Icons.Default.Search, "Find") { onFind(value) }
        IconAction(Icons.Default.Close, "Close find", onClick = onClose)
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
