package com.luminous.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebStorage
import android.widget.Toast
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.luminous.browser.data.BrowserDatabase
import com.luminous.browser.data.BrowserPreferences
import com.luminous.browser.data.BrowserSettings
import com.luminous.browser.data.Bookmark
import com.luminous.browser.data.HistoryEntry
import com.luminous.browser.privacy.RequestBlocker
import kotlinx.coroutines.launch
import java.net.URLEncoder

internal val Ink = Color(0xFF0C0E0D)
internal val Panel = Color(0xFF131715)
internal val Raised = Color(0xFF1A201D)
internal val Line = Color(0xFF2B322E)
internal val Muted = Color(0xFF929A95)
internal val Paper = Color(0xFFE9EDE9)
internal val Accent = Color(0xFFD3B47B)

private data class BrowserTab(val id: Long, var url: String, var title: String, val privateMode: Boolean)
private enum class Overlay { NONE, TABS, BOOKMARKS, HISTORY, PRIVACY, SETTINGS, ABOUT, MORE }

class MainActivity : androidx.activity.ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = BrowserDatabase.get(this)
        val preferences = BrowserPreferences(this)
        val blocker = RequestBlocker()
        val initialUrl = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
            ?.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }.orEmpty()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Ink, surface = Panel)) {
                LuminousBrowser(database, preferences, blocker, initialUrl)
            }
        }
    }
}

@Composable
private fun LuminousBrowser(database: BrowserDatabase, preferences: BrowserPreferences, blocker: RequestBlocker, initialUrl: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by preferences.settings.collectAsState(initial = BrowserSettings())
    val bookmarks by database.dao().bookmarks().collectAsState(initial = emptyList())
    val history by database.dao().history().collectAsState(initial = emptyList())
    val tabs = remember { mutableStateListOf(BrowserTab(1L, initialUrl, if (initialUrl.isBlank()) "New tab" else "Loading…", false)) }
    var selectedId by remember { mutableLongStateOf(1L) }
    val activeTab = tabs.firstOrNull { it.id == selectedId } ?: tabs.first()
    var address by remember(activeTab.id) { mutableStateOf(activeTab.url) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var isLoading by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableFloatStateOf(0f) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var marked by remember { mutableStateOf(false) }
    var showEnginePicker by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf<String?>(null) }
    var showTutorial by remember { mutableStateOf(false) }
    var tutorialStep by remember { mutableIntStateOf(0) }
    val keyboard = LocalSoftwareKeyboardController.current
    val progress by animateFloatAsState(pageProgress, label = "progress")

    LaunchedEffect(activeTab.url, activeTab.id) {
        marked = activeTab.url.isNotBlank() && runCatching { database.dao().isBookmarked(activeTab.url) }.getOrDefault(false)
    }

    fun openAddress(value: String, newTab: Boolean = false, privateMode: Boolean = activeTab.privateMode) {
        val query = value.trim()
        if (query.isEmpty()) return
        val target = resolveUrl(query, settings.searchEngine)
        val destination = if (newTab) BrowserTab((System.nanoTime()), target, "Loading…", privateMode) else activeTab.apply { url = target; title = "Loading…" }
        if (newTab) { tabs.add(destination); selectedId = destination.id }
        address = target
        overlay = Overlay.NONE
        keyboard?.hide()
    }

    fun addTab(privateMode: Boolean = false) {
        val tab = BrowserTab(System.nanoTime(), "", "New tab", privateMode)
        tabs.add(tab); selectedId = tab.id; address = ""; overlay = Overlay.NONE; webView = null
    }

    fun finishTutorial() {
        showTutorial = false
        tutorialStep = 0
        scope.launch { preferences.setTutorialCompleted(true) }
    }

    BackHandler(enabled = settings.consentAccepted && (showTutorial || overlay != Overlay.NONE || webView?.canGoBack() == true || activeTab.url.isNotBlank())) {
        when {
            showTutorial -> { showTutorial = false; tutorialStep = 0 }
            overlay != Overlay.NONE -> overlay = Overlay.NONE
            webView?.canGoBack() == true -> webView?.goBack()
            activeTab.url.isNotBlank() -> { activeTab.url = ""; address = ""; webView = null }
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
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrandMark(Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f).height(47.dp).clip(RoundedCornerShape(16.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(16.dp))) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (activeTab.url.isNotBlank() && activeTab.url.startsWith("https://")) {
                                Icon(Icons.Default.Lock, null, tint = Color(0xFF83CDAA), modifier = Modifier.size(15.dp))
                            } else Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = address,
                                onValueChange = { address = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                textStyle = TextStyle(color = Paper, fontSize = 14.sp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = { openAddress(address) }),
                                decorationBox = { inner ->
                                    if (address.isEmpty()) Text("Search or enter address", color = Muted, fontSize = 14.sp, maxLines = 1)
                                    inner()
                                }
                            )
                            if (address.isNotEmpty()) {
                                IconButtonSmall(Icons.Default.Close, "Clear address") { address = "" }
                            } else if (activeTab.url.isNotBlank()) {
                                IconButtonSmall(if (marked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "Bookmark page", tint = if (marked) Accent else Muted) {
                                    scope.launch {
                                        if (marked) database.dao().deleteBookmark(activeTab.url)
                                        else database.dao().saveBookmark(Bookmark(activeTab.url, activeTab.title.ifBlank { activeTab.url }))
                                        marked = !marked
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    IconButtonSmall(Icons.Default.Shield, "Privacy protection", tint = Accent) { overlay = Overlay.PRIVACY }
                    Box {
                        IconButtonSmall(Icons.Default.Tab, "Tabs: ${tabs.size}") { overlay = Overlay.TABS }
                        Box(Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 1.dp).size(13.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
                            Text(tabs.size.toString(), fontSize = 8.sp, color = Ink, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButtonSmall(Icons.Default.MoreVert, "Menu") { overlay = Overlay.MORE }
                }
                AnimatedVisibility(isLoading) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(2.dp), color = Accent, trackColor = Ink)
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (activeTab.url.isBlank()) {
                    HomeScreen(
                        onSearch = { openAddress(it) },
                        onEngine = { showEnginePicker = true },
                        engine = settings.searchEngine,
                        onBookmarkScreen = { overlay = Overlay.BOOKMARKS },
                        onHistoryScreen = { overlay = Overlay.HISTORY },
                        privateMode = activeTab.privateMode
                    )
                } else {
                    key(activeTab.id) {
                        BrowserWebView(
                            url = activeTab.url,
                            privateMode = activeTab.privateMode,
                            browserSettings = settings,
                            blocker = blocker,
                            onView = { webView = it },
                            onStart = { isLoading = true },
                            onProgress = { pageProgress = it / 100f },
                            onFinish = { url, title ->
                                isLoading = false
                                activeTab.url = url
                                activeTab.title = title.ifBlank { url }
                                address = url
                                if (!activeTab.privateMode && url.startsWith("http")) scope.launch { database.dao().addHistory(HistoryEntry(url = url, title = title.ifBlank { url })) }
                            },
                            onExternal = { uri -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) } }
                        )
                    }
                    if (findText != null) FindBar(findText!!, { findText = it }, { webView?.findAllAsync(it) }, { webView?.clearMatches(); findText = null })
                }
            }

            if (activeTab.url.isNotBlank()) {
                Row(Modifier.fillMaxWidth().height(54.dp).background(Panel).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButtonSmall(Icons.Default.ArrowBack, "Back", enabled = webView?.canGoBack() == true) { webView?.goBack() }
                    IconButtonSmall(Icons.Default.ArrowForward, "Forward", enabled = webView?.canGoForward() == true) { webView?.goForward() }
                    IconButtonSmall(if (isLoading) Icons.Default.Close else Icons.Default.Refresh, if (isLoading) "Stop loading" else "Reload") {
                        if (isLoading) webView?.stopLoading() else webView?.reload()
                    }
                    IconButtonSmall(Icons.Default.Home, "Home") { activeTab.url = ""; address = ""; webView = null }
                    IconButtonSmall(Icons.Default.Share, "Share page") {
                        val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, activeTab.url) }
                        context.startActivity(Intent.createChooser(share, "Share page"))
                    }
                }
            }
        }

        if (showEnginePicker) {
            AlertDialog(onDismissRequest = { showEnginePicker = false }, containerColor = Panel,
                title = { Text("Search engine", color = Paper) },
                text = { Column { listOf("DuckDuckGo", "Google", "Bing", "Brave Search").forEach { engine ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { scope.launch { preferences.setSearchEngine(engine) }; showEnginePicker = false }.padding(vertical = 13.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(engine, color = Paper, modifier = Modifier.weight(1f)); if (settings.searchEngine == engine) Icon(Icons.Default.Check, null, tint = Accent)
                    }
                } } }, confirmButton = { TextButton(onClick = { showEnginePicker = false }) { Text("Done") } })
        }

        when (overlay) {
            Overlay.TABS -> SheetPanel(onDismiss = { overlay = Overlay.NONE }, title = "Tabs · ${tabs.size}") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionPill("New tab", Icons.Default.Add, Modifier.weight(1f)) { addTab(false) }
                    ActionPill("Private", Icons.Default.VisibilityOff, Modifier.weight(1f)) { addTab(true) }
                }
                Spacer(Modifier.height(14.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 440.dp)) {
                    items(tabs, key = { it.id }) { tab ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (tab.id == selectedId) Raised else Panel).clickable {
                            selectedId = tab.id; address = tab.url; overlay = Overlay.NONE; webView = null
                        }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (tab.privateMode) Icons.Default.VisibilityOff else Icons.Default.Public, null, tint = if (tab.privateMode) Accent else Muted, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) { Text(tab.title.ifBlank { "New tab" }, color = Paper, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(if (tab.privateMode) "Private tab" else tab.url.ifBlank { "Start browsing" }, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            IconButtonSmall(Icons.Default.Close, "Close tab") {
                                val idx = tabs.indexOfFirst { it.id == tab.id }; tabs.remove(tab)
                                if (tabs.isEmpty()) addTab() else if (selectedId == tab.id) { val next = tabs[(idx - 1).coerceAtLeast(0)]; selectedId = next.id; address = next.url; webView = null }
                            }
                        }
                    }
                }
            }
            Overlay.BOOKMARKS -> SheetPanel(onDismiss = { overlay = Overlay.NONE }, title = "Bookmarks") {
                if (bookmarks.isEmpty()) EmptyMessage("Your saved pages appear here.")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 500.dp)) {
                    items(bookmarks, key = { it.url }) { item -> ListEntry(item.title, item.url, Icons.Default.Bookmark, onClick = { openAddress(item.url) }, trailing = { IconButtonSmall(Icons.Default.DeleteOutline, "Remove bookmark") { scope.launch { database.dao().deleteBookmark(item.url) } } }) }
                }
            }
            Overlay.HISTORY -> SheetPanel(onDismiss = { overlay = Overlay.NONE }, title = "Recent history") {
                if (history.isEmpty()) EmptyMessage("Pages you visit will appear here. Private tabs are never recorded.")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 500.dp)) {
                    items(history, key = { it.id }) { item -> ListEntry(item.title, item.url, Icons.Default.History, onClick = { openAddress(item.url) }) }
                }
                TextButton(onClick = { scope.launch { database.dao().clearHistory() } }) { Text("Clear browsing history", color = Accent) }
            }
            Overlay.PRIVACY -> SheetPanel(onDismiss = { overlay = Overlay.NONE }, title = "Privacy protection") {
                Text("Protection runs locally on this device.", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                SettingSwitch("Block ads", "Block requests to known ad domains", settings.adBlocking) { scope.launch { preferences.setAdBlocking(it) } }
                SettingSwitch("Block trackers", "Block known analytics and tracking hosts", settings.trackerBlocking) { scope.launch { preferences.setTrackerBlocking(it) } }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Raised).padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text("Blocked this session", color = Paper, fontWeight = FontWeight.Medium); Text("Counts reflect requests intercepted on this device", color = Muted, fontSize = 11.sp) }
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("Ads", blocker.adsBlocked.toString(), Modifier.weight(1f))
                    MetricCard("Trackers", blocker.trackersBlocked.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Text("Ruleset is a small built-in starter list; it is not automatically updated. Some ads or trackers may not be blocked.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                if (activeTab.url.startsWith("https://")) Text("\nSecure connection · HTTPS", color = Color(0xFF83CDAA), fontSize = 12.sp)
            }
            Overlay.SETTINGS -> SheetPanel(onDismiss = { overlay = Overlay.NONE }, title = "Settings") {
                Text("PRIVACY", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                SettingSwitch("Ad blocking", "Filter known ad requests on device", settings.adBlocking) { scope.launch { preferences.setAdBlocking(it) } }
                SettingSwitch("Tracker protection", "Filter known analytics requests", settings.trackerBlocking) { scope.launch { preferences.setTrackerBlocking(it) } }
                SettingSwitch("Desktop site", "Use a desktop browser identity", settings.desktopMode) { enabled ->
                    scope.launch { preferences.setDesktopMode(enabled) }
                    webView?.settings?.userAgentString = if (enabled) DESKTOP_UA else android.webkit.WebSettings.getDefaultUserAgent(context)
                    webView?.reload()
                }
                Text("BROWSER", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                ListEntry("Search engine", settings.searchEngine, Icons.Default.Search, onClick = { showEnginePicker = true })
                ListEntry("Bookmarks", "${bookmarks.size} saved pages", Icons.Default.Bookmark, onClick = { overlay = Overlay.BOOKMARKS })
                ListEntry("Browsing history", "${history.size} recent pages", Icons.Default.History, onClick = { overlay = Overlay.HISTORY })
                Text("VPN", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                Text("VPN provider required. Luminous does not include VPN servers or claim to create an encrypted tunnel.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 6.dp))
                TextButton(onClick = { scope.launch { database.dao().clearHistory(); CookieManager.getInstance().removeAllCookies(null); WebStorage.getInstance().deleteAllData(); Toast.makeText(context, "Browsing data cleared", Toast.LENGTH_SHORT).show() } }) { Text("Clear browsing data", color = Accent) }
            }
            Overlay.MORE -> SheetPanel(onDismiss = { overlay = Overlay.NONE }, title = "Browser") {
                ListEntry("Bookmarks", "Saved pages", Icons.Default.Bookmark, onClick = { overlay = Overlay.BOOKMARKS })
                ListEntry("History", "Recently visited", Icons.Default.History, onClick = { overlay = Overlay.HISTORY })
                ListEntry("Find in page", "Search this website", Icons.Default.FindInPage, onClick = { overlay = Overlay.NONE; findText = "" })
                ListEntry("Copy address", "Copy current page URL", Icons.Default.ContentCopy, onClick = { (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("URL", activeTab.url)); Toast.makeText(context, "Address copied", Toast.LENGTH_SHORT).show(); overlay = Overlay.NONE })
                ListEntry("Settings", "Privacy and browser preferences", Icons.Default.Settings, onClick = { overlay = Overlay.SETTINGS })
                ListEntry("How to use Luminous", "A short interactive tour", Icons.Default.HelpOutline, onClick = { overlay = Overlay.NONE; tutorialStep = 0; showTutorial = true })
                ListEntry("About Luminous", "What this browser does and does not do", Icons.Default.Info, onClick = { overlay = Overlay.ABOUT })
            }
            Overlay.ABOUT -> SheetPanel(onDismiss = { overlay = Overlay.NONE }, title = "About Luminous") {
                AboutContent(onTour = { overlay = Overlay.NONE; tutorialStep = 0; showTutorial = true })
            }
            Overlay.NONE -> Unit
        }
    }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserWebView(
    url: String,
    privateMode: Boolean,
    browserSettings: BrowserSettings,
    blocker: RequestBlocker,
    onView: (WebView) -> Unit,
    onStart: () -> Unit,
    onProgress: (Int) -> Unit,
    onFinish: (String, String) -> Unit,
    onExternal: (Uri) -> Unit
) {
    val context = LocalContext.current
    val latestFinish by rememberUpdatedState(onFinish)
    val latestStart by rememberUpdatedState(onStart)
    val latestProgress by rememberUpdatedState(onProgress)
    val latestExternal by rememberUpdatedState(onExternal)
    val latestSettings by rememberUpdatedState(browserSettings)
    val latestUrl by rememberUpdatedState(url)
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = !privateMode
                settings.databaseEnabled = !privateMode
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.safeBrowsingEnabled = true
                settings.loadsImagesAutomatically = true
                settings.blockNetworkImage = false
                settings.cacheMode = if (privateMode) android.webkit.WebSettings.LOAD_NO_CACHE else android.webkit.WebSettings.LOAD_DEFAULT
                settings.userAgentString = if (browserSettings.desktopMode) DESKTOP_UA else android.webkit.WebSettings.getDefaultUserAgent(ctx)
                if (privateMode) {
                    CookieManager.getInstance().setAcceptCookie(false)
                    CookieManager.getInstance().removeAllCookies { cleared ->
                        if (cleared && latestUrl.isNotBlank()) post { loadUrl(latestUrl) }
                    }
                    WebStorage.getInstance().deleteAllData()
                } else CookieManager.getInstance().setAcceptCookie(true)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val uri = request.url
                        if (uri.scheme == "http" || uri.scheme == "https") return false
                        latestExternal(uri); return true
                    }
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
                        val s = latestSettings
                        if (blocker.shouldBlock(request.url.toString(), s.adBlocking, s.trackerBlocking)) {
                            return android.webkit.WebResourceResponse("text/plain", "utf-8", 204, "Blocked", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { latestStart() }
                    override fun onPageFinished(view: WebView, url: String?) { latestFinish(url ?: view.url.orEmpty(), view.title.orEmpty()) }
                    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) { handler.cancel() }
                    override fun onSafeBrowsingHit(view: WebView, request: WebResourceRequest, threatType: Int, callback: SafeBrowsingResponse) { callback.backToSafety(true) }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) { latestProgress(newProgress) }
                    override fun onPermissionRequest(request: android.webkit.PermissionRequest) { request.deny() }
                }
                setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
                    runCatching {
                        val fileName = java.io.File(android.webkit.URLUtil.guessFileName(downloadUrl, contentDisposition, mimeType)).name
                        val request = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                            setMimeType(mimeType)
                            addRequestHeader("User-Agent", userAgent)
                            CookieManager.getInstance().getCookie(downloadUrl)?.let { addRequestHeader("Cookie", it) }
                            setTitle(fileName)
                            setDescription("Downloading with Luminous")
                            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                            } else {
                                setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, fileName)
                            }
                        }
                        (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                        Toast.makeText(ctx, "Download started", Toast.LENGTH_SHORT).show()
                    }.onFailure { Toast.makeText(ctx, "Could not start download", Toast.LENGTH_SHORT).show() }
                }
                onView(this)
                if (!privateMode) loadUrl(url)
                tag = url
            }
        },
        update = { view ->
            onView(view)
            if (view.tag != url && url.isNotBlank()) { view.tag = url; if (view.url != url) view.loadUrl(url) }
            view.settings.userAgentString = if (browserSettings.desktopMode) DESKTOP_UA else android.webkit.WebSettings.getDefaultUserAgent(context)
        },
        onRelease = { view ->
            if (privateMode) {
                CookieManager.getInstance().setAcceptCookie(true)
                WebStorage.getInstance().deleteAllData()
                view.clearCache(true); view.clearHistory(); view.destroy()
            } else view.destroy()
        }
    )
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
        Text(if (privateMode) "PRIVATE SESSION" else "A QUIETER START", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
        Spacer(Modifier.height(13.dp))
        Text(
            if (privateMode) "A little room\nto explore." else "The web,\nwithout the noise.",
            color = Paper, fontSize = 37.sp, lineHeight = 42.sp, fontWeight = FontWeight.Light,
            letterSpacing = (-1.1).sp
        )
        Spacer(Modifier.height(13.dp))
        Text(
            if (privateMode) "This tab is kept out of your local history." else "No feed to catch up on. Just a place to go where you meant to.",
            color = Muted, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.widthIn(max = 300.dp)
        )
        Spacer(Modifier.height(34.dp))
        Row(
            Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(14.dp)).background(Panel)
                .border(1.dp, Line, RoundedCornerShape(14.dp)).padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = Accent, modifier = Modifier.size(19.dp))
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
                IconButtonSmall(Icons.Default.ArrowForward, "Search") { onSearch(query); keyboard?.hide() }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 11.dp, bottom = 34.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SEARCH WITH", color = Muted, fontSize = 9.sp, letterSpacing = 1.6.sp)
            Spacer(Modifier.width(10.dp))
            Text(engineLabel(engine), color = Paper, fontSize = 12.sp, modifier = Modifier.clickable { onEngine() })
            Icon(Icons.Default.ExpandMore, null, tint = Accent, modifier = Modifier.size(17.dp).clickable { onEngine() })
            Spacer(Modifier.weight(1f))
            Text("CHANGE", color = Accent, fontSize = 9.sp, letterSpacing = 1.3.sp, modifier = Modifier.clickable { onEngine() })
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
        Icon(icon, null, tint = Accent, modifier = Modifier.size(18.dp))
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
internal fun BrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(9.dp)).background(Panel)
            .border(1.dp, Accent.copy(alpha = .6f), RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text("L", color = Accent, fontSize = 19.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun IconButtonSmall(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, tint: Color = Muted, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(38.dp)) { Icon(icon, description, tint = if (enabled) tint else tint.copy(alpha = .35f), modifier = Modifier.size(19.dp)) }
}

@Composable
private fun SheetPanel(onDismiss: () -> Unit, title: String, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .48f)).clickable(onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(Panel).clickable(enabled = false) {}.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 26.dp)) {
            Box(Modifier.width(34.dp).height(4.dp).clip(CircleShape).background(Line).align(Alignment.CenterHorizontally))
            Row(Modifier.fillMaxWidth().padding(top = 15.dp, bottom = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Paper, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButtonSmall(Icons.Default.Close, "Close") { onDismiss() }
            }
            content()
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 14.dp)) { Text(title, color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Medium); Text(subtitle, color = Muted, fontSize = 11.sp, lineHeight = 15.sp) }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ListEntry(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable(onClick = onClick).padding(vertical = 11.dp, horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Accent, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(title, color = Paper, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(detail, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }; trailing?.invoke()
    }
}

@Composable
private fun ActionPill(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(Raised).clickable(onClick = onClick), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Accent, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(7.dp)); Text(label, color = Paper, fontSize = 12.sp) }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Raised).padding(14.dp)) { Text(value, color = Paper, fontSize = 22.sp, fontWeight = FontWeight.SemiBold); Text(label, color = Muted, fontSize = 11.sp) }
}

@Composable
private fun EmptyMessage(message: String) { Text(message, color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)) }

@Composable
private fun FindBar(value: String, onValue: (String) -> Unit, onFind: (String) -> Unit, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().wrapContentWidth(Alignment.End).padding(10.dp).clip(RoundedCornerShape(14.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(14.dp)).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(value, onValue, Modifier.widthIn(min = 100.dp, max = 200.dp), singleLine = true, textStyle = TextStyle(color = Paper, fontSize = 13.sp), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onFind(value) }), decorationBox = { inner -> if (value.isEmpty()) Text("Find in page", color = Muted); inner() })
        IconButtonSmall(Icons.Default.Search, "Find") { onFind(value) }; IconButtonSmall(Icons.Default.Close, "Close find", onClick = onClose)
    }
}

internal fun resolveUrl(input: String, engine: String): String {
    val trimmed = input.trim()
    val hasHostShape = trimmed.contains('.') && !trimmed.contains(' ')
    val hasSafeWebScheme = trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)
    if (hasSafeWebScheme) return trimmed
    if (hasHostShape) return "https://$trimmed"
    val encoded = URLEncoder.encode(trimmed, "UTF-8")
    return when (engine) {
        "Google" -> "https://www.google.com/search?q=$encoded"
        "Bing" -> "https://www.bing.com/search?q=$encoded"
        "Brave Search" -> "https://search.brave.com/search?q=$encoded"
        else -> "https://duckduckgo.com/?q=$encoded"
    }
}

private fun engineLabel(engine: String) = when (engine) { "DuckDuckGo" -> "DuckDuckGo"; "Brave Search" -> "Brave"; else -> engine }

private const val DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
