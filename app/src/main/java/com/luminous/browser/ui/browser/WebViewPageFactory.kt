package com.luminous.browser.ui.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import com.luminous.browser.privacy.BlockCategory
import com.luminous.browser.privacy.BlockedKind
import com.luminous.browser.privacy.BlockedPage
import com.luminous.browser.privacy.InterceptOutcome
import com.luminous.browser.privacy.RequestInterceptionPolicy
import com.luminous.browser.privacy.countingKindFor
import com.luminous.browser.ui.tabs.BrowserTab

internal const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

/**
 * Late-bound callbacks for a page.
 *
 * A WebView is created once and outlives many recompositions, so its clients cannot capture
 * Compose state directly — they would capture the state of the composition that created them.
 * The composition refreshes these fields on every pass instead, and the clients always read the
 * current values. `classify` and `onBlockedRequest` are called from WebView's background
 * interception threads and must therefore stay free of Compose state.
 */
internal class LatestPageCallbacks {

    /**
     * Classifies one request URL for the given privacy mode. Pure: the implementation must not
     * mutate statistics — counting happens in [onBlockedRequest], from the served outcome.
     */
    var classify: (url: String, privateTab: Boolean) -> BlockCategory = { _, _ -> BlockCategory.NONE }

    /**
     * Called once for each blocked request, with the outcome that was actually served.
     *
     * This is the only place a blocking statistic is recorded, so allowed requests can never be
     * counted and one interception can never be counted twice.
     */
    var onBlockedRequest: (category: BlockCategory, kind: BlockedKind, privateTab: Boolean) -> Unit =
        { _, _, _ -> }

    var onPageStarted: (Long) -> Unit = {}
    var onPageFinished: (PageFinishedInfo) -> Unit = {}
    var onHistoryChanged: (Long, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> }
    var onProgress: (Long, Int) -> Unit = { _, _ -> }
    var onExternal: (Uri) -> Unit = {}
}

/**
 * Everything the UI needs when a page commits.
 *
 * [wasBlockedPage] is true when this document is the block page Luminous served for a blocked
 * top-level navigation, so it can be kept out of browsing history and titled honestly.
 */
internal data class PageFinishedInfo(
    val tabId: Long,
    val url: String,
    val title: String,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val wasBlockedPage: Boolean
)

/** The parts of a [PageHandle] that only exist on Android. */
internal interface ViewPageHandle : PageHandle {
    val view: View

    /** Loads [url] only if the page is not already there and it was not the last request. */
    fun navigateTo(url: String?)

    /** Applies the desktop/mobile identity without reloading, so history survives. */
    fun applyDesktopMode(desktop: Boolean)

    /** The live WebView, for the toolbar's find-in-page and back/forward queries. */
    val webView: WebView
}

@SuppressLint("SetJavaScriptEnabled")
internal fun createPageHandle(
    context: Context,
    tab: BrowserTab,
    callbacks: LatestPageCallbacks
): ViewPageHandle {
    val private = tab.privateTab
    // Which document, if any, we substituted for a blocked top-level navigation in this page.
    val blockedDocumentUrl = java.util.concurrent.atomic.AtomicReference<String?>(null)
    val webView = WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = !private
        settings.databaseEnabled = !private
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.safeBrowsingEnabled = true
        settings.loadsImagesAutomatically = true
        settings.blockNetworkImage = false
        settings.cacheMode = if (private) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        settings.userAgentString = WebSettings.getDefaultUserAgent(context)

        // The cookie jar is process-global in WebView; accepting cookies is toggled around the
        // private boundary exactly as before. This is not cookie isolation and is not described
        // as such (see README "Deliberate limitations").
        CookieManager.getInstance().setAcceptCookie(!private)

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                if (uri.scheme == "http" || uri.scheme == "https") return false
                callbacks.onExternal(uri)
                return true
            }

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val url = request.url?.toString()

                // One classification per request, and it decides nothing by itself: the policy
                // below still owns the allow/block decision.
                val category = callbacks.classify(url.orEmpty(), private)

                val outcome = RequestInterceptionPolicy.decide(
                    url = url,
                    isForMainFrame = request.isForMainFrame,
                    method = request.method,
                    shouldBlock = { category != BlockCategory.NONE }
                )

                // Remember which document we substituted, so onPageFinished can report it as a
                // block page and it never reaches browsing history. Written on the interception
                // thread, read on the UI thread.
                if (request.isForMainFrame) {
                    blockedDocumentUrl.set((outcome as? InterceptOutcome.BlockMainFrame)?.url)
                }

                // Statistics are recorded from the outcome, never from the decision, so an allowed
                // request cannot be counted and this call site cannot be reached twice for one
                // interception. Page lifecycle callbacks (started/finished/history) never count.
                countingKindFor(outcome)?.let { kind ->
                    callbacks.onBlockedRequest(category, kind, private)
                }

                return when (outcome) {
                    is InterceptOutcome.Allow -> super.shouldInterceptRequest(view, request)
                    is InterceptOutcome.BlockSubresource -> blockedSubresourceResponse()
                    is InterceptOutcome.BlockMainFrame -> blockedMainFrameResponse(outcome)
                }
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                callbacks.onPageStarted(tab.id)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                val finishedUrl = url ?: view.url.orEmpty()
                val blockedUrl = blockedDocumentUrl.get()
                callbacks.onPageFinished(
                    PageFinishedInfo(
                        tabId = tab.id,
                        url = finishedUrl,
                        title = view.title.orEmpty(),
                        canGoBack = view.canGoBack(),
                        canGoForward = view.canGoForward(),
                        wasBlockedPage = blockedUrl != null && blockedUrl == finishedUrl
                    )
                )
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                // Back/forward availability changes here, including for history API navigation.
                callbacks.onHistoryChanged(
                    tab.id,
                    url ?: view.url.orEmpty(),
                    view.title.orEmpty(),
                    view.canGoBack(),
                    view.canGoForward()
                )
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                callback.backToSafety(true)
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                callbacks.onProgress(tab.id, newProgress)
            }

            override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                request.deny()
            }
        }

        setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
            runCatching {
                val fileName = java.io.File(
                    android.webkit.URLUtil.guessFileName(downloadUrl, contentDisposition, mimeType)
                ).name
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
                        setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                    }
                }
                (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                Toast.makeText(context, "Download started", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Could not start download", Toast.LENGTH_SHORT).show()
            }
        }
    }

    return WebViewPageHandle(webView, tab.id, tab.privateTab)
}

/** Blocked subresource: unchanged behaviour — no body, no visible surface. */
private fun blockedSubresourceResponse(): WebResourceResponse =
    WebResourceResponse(
        "text/plain",
        "utf-8",
        204,
        "Blocked",
        emptyMap(),
        java.io.ByteArrayInputStream(ByteArray(0))
    )

/**
 * Blocked top-level navigation.
 *
 * Never an empty 204: that produced a blank document. This serves a complete, inert page instead —
 * no scripts, no subresources, no navigation — so nothing is fetched from the blocked origin and
 * there is no redirect to loop on.
 */
private fun blockedMainFrameResponse(outcome: InterceptOutcome.BlockMainFrame): WebResourceResponse {
    val html = BlockedPage.html(outcome.url, outcome.host)
    return WebResourceResponse(
        "text/html",
        "utf-8",
        200,
        "Blocked by Luminous",
        mapOf(
            "Cache-Control" to "no-store",
            "Content-Security-Policy" to "default-src 'none'; style-src 'unsafe-inline'",
            "X-Content-Type-Options" to "nosniff"
        ),
        java.io.ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))
    )
}

/**
 * A WebView plus its lifecycle.
 *
 * [destroyPage] is idempotent and detaches from any parent first, because destroying an attached
 * WebView leaks its renderer.
 */
internal class WebViewPageHandle(
    override val webView: WebView,
    override val tabId: Long,
    override val privateTab: Boolean
) : ViewPageHandle {

    override val view: View get() = webView

    private var lastRequestedUrl: String? = null
    private var paused = false
    private var destroyed = false

    override fun navigateTo(url: String?) {
        if (destroyed) return
        if (url.isNullOrBlank()) return
        if (url == lastRequestedUrl) return
        if (webView.url == url) {
            lastRequestedUrl = url
            return
        }
        lastRequestedUrl = url
        webView.loadUrl(url)
    }

    override fun applyDesktopMode(desktop: Boolean) {
        if (destroyed) return
        val target = if (desktop) DESKTOP_USER_AGENT else WebSettings.getDefaultUserAgent(webView.context)
        if (webView.settings.userAgentString != target) {
            webView.settings.userAgentString = target
        }
    }

    override fun pausePage() {
        if (destroyed || paused) return
        paused = true
        webView.onPause()
    }

    override fun resumePage() {
        if (destroyed || !paused) return
        paused = false
        webView.onResume()
    }

    override fun destroyPage() {
        if (destroyed) return
        destroyed = true
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.clearHistory()
        webView.removeAllViews()
        webView.destroy()
    }
}
