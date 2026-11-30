package com.luminous.browser.ui.browser

import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.luminous.browser.ui.tabs.BrowserTab

/**
 * Tracks which page is currently attached to the container. A plain holder, not Compose state:
 * attach/detach happens inside `AndroidView.update`/`onRelease`, and writing snapshot state from
 * those callbacks would queue needless recompositions.
 */
private class PageAttachment {
    var handle: ViewPageHandle? = null
}

/**
 * Hosts the active tab's page inside one stable [FrameLayout].
 *
 * The crucial difference from the previous implementation: this composable is **not** keyed by tab
 * id, and [AndroidView]'s `onRelease` never destroys a WebView. Switching tabs *detaches* one page
 * (pausing it) and *attaches* another, so the detached WebView keeps its loaded page, scroll
 * position and back/forward list. Returning to a tab is instant and history is intact.
 *
 * A page is destroyed only when the store evicts it (LRU cap), when its tab closes, or when the
 * Activity really goes away.
 *
 * `LocalLifecycleOwner` here is the Compose UI one, deprecated in favour of
 * `androidx.lifecycle.compose.LocalLifecycleOwner`; migrating needs `lifecycle-runtime-compose`,
 * and this step deliberately adds no dependency. Behaviour is identical.
 */
@Composable
internal fun TabWebViewHost(
    store: TabWebViewStore,
    tab: BrowserTab,
    desktopMode: Boolean,
    onActiveWebView: (WebView?) -> Unit
) {
    val latestTab by rememberUpdatedState(tab)
    val latestDesktop by rememberUpdatedState(desktopMode)
    val latestOnActive by rememberUpdatedState(onActiveWebView)

    // One page instance per tab: created on first display, reused on every return.
    val handle = remember(tab.id, tab.privateTab) { store.obtain(tab) as ViewPageHandle }
    val attachment = remember { PageAttachment() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Publish the live WebView so the toolbar can offer find-in-page, reload and stop.
    DisposableEffect(handle) {
        latestOnActive(handle.webView)
        onDispose { latestOnActive(null) }
    }

    // The attached page pauses with the Activity; detached pages were already paused on detach.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> attachment.handle?.pausePage()
                Lifecycle.Event.ON_START -> attachment.handle?.resumePage()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context -> FrameLayout(context) },
        update = { container ->
            val previous = attachment.handle
            if (previous !== handle) {
                previous?.pausePage()
                (previous?.view?.parent as? ViewGroup)?.removeView(previous.view)
                container.removeAllViews()
                (handle.view.parent as? ViewGroup)?.removeView(handle.view)
                container.addView(
                    handle.view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                handle.resumePage()
                attachment.handle = handle
            }
            handle.applyDesktopMode(latestDesktop)
            handle.navigateTo(latestTab.url)
        },
        onRelease = { container ->
            // Leaving composition (start page shown, tab switched, Activity stopping) is not death:
            // detach and pause, keep the page resident.
            val current = attachment.handle
            current?.pausePage()
            (current?.view?.parent as? ViewGroup)?.removeView(current.view)
            container.removeAllViews()
            attachment.handle = null
        }
    )
}
