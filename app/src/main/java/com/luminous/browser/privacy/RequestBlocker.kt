package com.luminous.browser.privacy

import android.net.Uri

/**
 * Small local starter ruleset. Blocking is device-side; no browsing requests are sent to a service.
 *
 * Matching is **pure**: it reports what a request is and never mutates anything. Counting lives in
 * [BlockingStats] and is driven by the served outcome, so calling this (once, or a hundred times) can
 * never change a statistic.
 *
 * The rules themselves are untouched from the previous implementation — same host sets, same
 * `Uri`-based host extraction, same allowlist test, same "ad wins over tracker" precedence — only the
 * return type changed from `Boolean` to [BlockCategory] so the caller can classify the block.
 */
internal class RequestBlocker {

    private val adHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "adnxs.com", "adform.net", "adsrvr.org", "taboola.com", "outbrain.com", "criteo.com",
        "amazon-adsystem.com", "pubmatic.com", "rubiconproject.com", "openx.net", "adcolony.com"
    )
    private val trackerHosts = setOf(
        "google-analytics.com", "googletagmanager.com", "connect.facebook.net", "facebook.net",
        "hotjar.com", "mixpanel.com", "segment.io", "amplitude.com", "scorecardresearch.com",
        "quantserve.com", "clarity.ms", "bat.bing.com", "newrelic.com", "nr-data.net"
    )

    /**
     * Classifies one request URL.
     *
     * Host extraction is deliberately unchanged (`Uri.parse(...).host`): switching to a hand-written
     * parser would alter edge-case behaviour, and this step must not change what gets blocked.
     */
    fun classify(
        url: String,
        adsEnabled: Boolean,
        trackersEnabled: Boolean,
        allowlistedHost: String? = null
    ): BlockCategory {
        val host = runCatching { Uri.parse(url).host?.lowercase()?.trimEnd('.') }.getOrNull()
        return classifyHost(host, adsEnabled, trackersEnabled, allowlistedHost)
    }

    /**
     * Pure host-level matching — the part the unit tests exercise.
     *
     * A single-label host (`localhost`, an intranet name) is never matched, and an allowlisted host
     * matches both itself and its subdomains. Ads are reported in preference to trackers, exactly as
     * the previous `if (ad) … else if (tracker)` did.
     */
    internal fun classifyHost(
        host: String?,
        adsEnabled: Boolean,
        trackersEnabled: Boolean,
        allowlistedHost: String? = null
    ): BlockCategory {
        if (host == null) return BlockCategory.NONE
        if (!host.contains('.')) return BlockCategory.NONE
        if (allowlistedHost?.let { host == it || host.endsWith(".$it") } == true) return BlockCategory.NONE
        val ad = adsEnabled && adHosts.any { host == it || host.endsWith(".$it") }
        val tracker = trackersEnabled && trackerHosts.any { host == it || host.endsWith(".$it") }
        return when {
            ad -> BlockCategory.AD
            tracker -> BlockCategory.TRACKER
            else -> BlockCategory.NONE
        }
    }
}
