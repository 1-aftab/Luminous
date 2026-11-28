package com.luminous.browser.privacy

import android.net.Uri

/** Small local starter ruleset. Blocking is device-side; no browsing requests are sent to a service. */
class RequestBlocker {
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

    @Volatile var adsBlocked: Int = 0
        private set
    @Volatile var trackersBlocked: Int = 0
        private set

    fun shouldBlock(url: String, adsEnabled: Boolean, trackersEnabled: Boolean, allowlistedHost: String? = null): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase()?.trimEnd('.') }.getOrNull() ?: return false
        if (!host.contains('.') || allowlistedHost?.let { host == it || host.endsWith(".$it") } == true) return false
        val ad = adsEnabled && adHosts.any { host == it || host.endsWith(".$it") }
        val tracker = trackersEnabled && trackerHosts.any { host == it || host.endsWith(".$it") }
        if (ad) adsBlocked++
        else if (tracker) trackersBlocked++
        return ad || tracker
    }
}
