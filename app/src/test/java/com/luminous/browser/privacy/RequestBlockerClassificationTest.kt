package com.luminous.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Matching behaviour that must not drift while the counters were reworked.
 *
 * The host sets, the subdomain rule, the single-label rule and the allowlist rule are exactly the
 * ones that shipped before; only the return type changed. These tests are the guarantee that Step 3
 * did not quietly change what gets blocked.
 */
class RequestBlockerClassificationTest {

    private val blocker = RequestBlocker()

    private fun classify(
        host: String?,
        ads: Boolean = true,
        trackers: Boolean = true,
        allowlisted: String? = null
    ): BlockCategory = blocker.classifyHost(host, ads, trackers, allowlisted)

    @Test
    fun adHostIsAnAd() {
        assertEquals(BlockCategory.AD, classify("doubleclick.net"))
        assertEquals(BlockCategory.AD, classify("adsrvr.org"))
        assertEquals(BlockCategory.AD, classify("amazon-adsystem.com"))
    }

    @Test
    fun adSubdomainIsAnAd() {
        assertEquals(BlockCategory.AD, classify("ad.doubleclick.net"))
        assertEquals(BlockCategory.AD, classify("pagead2.googlesyndication.com"))
    }

    @Test
    fun trackerHostIsATracker() {
        assertEquals(BlockCategory.TRACKER, classify("google-analytics.com"))
        assertEquals(BlockCategory.TRACKER, classify("connect.facebook.net"))
        assertEquals(BlockCategory.TRACKER, classify("segment.io"))
    }

    @Test
    fun trackerSubdomainIsATracker() {
        assertEquals(BlockCategory.TRACKER, classify("www.google-analytics.com"))
        assertEquals(BlockCategory.TRACKER, classify("region1.google-analytics.com"))
    }

    @Test
    fun unrelatedHostIsLeftAlone() {
        assertEquals(BlockCategory.NONE, classify("example.com"))
        assertEquals(BlockCategory.NONE, classify("news.example.org"))
    }

    @Test
    fun lookalikeHostsAreNotMatched() {
        // A suffix rule that forgot the dot would block these; the matcher must not.
        assertEquals(BlockCategory.NONE, classify("notdoubleclick.net"))
        assertEquals(BlockCategory.NONE, classify("doubleclick.net.example.com"))
        assertEquals(BlockCategory.NONE, classify("evil-google-analytics.com"))
    }

    @Test
    fun singleLabelHostsAreNeverMatched() {
        assertEquals(BlockCategory.NONE, classify("localhost"))
        assertEquals(BlockCategory.NONE, classify("intranet"))
        assertEquals(BlockCategory.NONE, classify(""))
    }

    @Test
    fun unknownHostIsNotMatched() {
        assertEquals(BlockCategory.NONE, classify(null))
    }

    @Test
    fun disablingAdsStillBlocksTrackers() {
        assertEquals(BlockCategory.NONE, classify("doubleclick.net", ads = false))
        assertEquals(BlockCategory.TRACKER, classify("google-analytics.com", ads = false))
    }

    @Test
    fun disablingTrackersStillBlocksAds() {
        assertEquals(BlockCategory.AD, classify("doubleclick.net", trackers = false))
        assertEquals(BlockCategory.NONE, classify("google-analytics.com", trackers = false))
    }

    @Test
    fun bothSwitchesOffBlockNothing() {
        assertEquals(BlockCategory.NONE, classify("doubleclick.net", ads = false, trackers = false))
        assertEquals(BlockCategory.NONE, classify("google-analytics.com", ads = false, trackers = false))
    }

    @Test
    fun allowlistCoversTheHostAndItsSubdomains() {
        assertEquals(BlockCategory.NONE, classify("doubleclick.net", allowlisted = "doubleclick.net"))
        assertEquals(BlockCategory.NONE, classify("ad.doubleclick.net", allowlisted = "doubleclick.net"))
    }

    @Test
    fun allowlistForOneHostDoesNotUnblockAnother() {
        assertEquals(BlockCategory.AD, classify("doubleclick.net", allowlisted = "example.com"))
        assertEquals(
            BlockCategory.TRACKER,
            classify("google-analytics.com", allowlisted = "doubleclick.net")
        )
    }

    @Test
    fun allowlistSuffixMustBeAHostBoundary() {
        // Allowing "click.net" must not silently unblock "doubleclick.net": the match has to be on
        // a dot boundary, not on a string tail.
        assertEquals(BlockCategory.AD, classify("doubleclick.net", allowlisted = "click.net"))
        // Allowing a parent domain really does cover its children.
        assertEquals(BlockCategory.NONE, classify("a.b.example.com", allowlisted = "example.com"))
    }
}
