package com.luminous.browser.privacy

import android.content.Context
import java.util.concurrent.atomic.AtomicInteger

/**
 * Request blocker used by the WebView interceptor.
 *
 * The Brave-derived native matcher uses cached EasyList, Fanboy's Annoyance and EasyPrivacy
 * subscriptions, refreshed over HTTPS at most once per day. Compact built-in host rules remain as
 * an offline starter fallback when no downloaded list is available.
 */
class RequestBlocker(context: Context) {
    private val engine = sharedEngine(context)
    private val adCount = AtomicInteger(0)
    private val trackerCount = AtomicInteger(0)

    val adsBlocked: Int get() = adCount.get()
    val trackersBlocked: Int get() = trackerCount.get()

    internal suspend fun initializeAndUpdate() = engine.initializeAndUpdate()

    fun shouldBlock(
        url: String,
        sourceUrl: String?,
        isMainFrame: Boolean,
        accept: String?,
        destination: String?,
        adsEnabled: Boolean,
        trackersEnabled: Boolean,
        allowlistedHost: String? = null
    ): Boolean {
        return when (engine.shouldBlock(url, sourceUrl, isMainFrame, adsEnabled, trackersEnabled, accept, destination, allowlistedHost)) {
            BlockCategory.AD -> { adCount.incrementAndGet(); true }
            BlockCategory.TRACKER -> { trackerCount.incrementAndGet(); true }
            null -> false
        }
    }

    fun cosmeticCssFor(host: String): String = engine.cosmeticCssFor(host)

    companion object {
        @Volatile private var processEngine: AdblockFilterEngine? = null

        private fun sharedEngine(context: Context): AdblockFilterEngine =
            processEngine ?: synchronized(this) {
                processEngine ?: AdblockFilterEngine(context.applicationContext).also { processEngine = it }
            }
    }
}
