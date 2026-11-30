package com.luminous.browser.privacy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What may enter local browsing history.
 *
 * The interesting case is the blocked navigation: the user tried to reach an ad domain, Luminous
 * refused, and the refusal page must not be recorded as a visit.
 */
class HistoryPolicyTest {

    @Test
    fun ordinaryPageIsRecorded() {
        assertTrue(HistoryPolicy.shouldRecord("https://example.com/a", privateTab = false, wasBlockedPage = false))
        assertTrue(HistoryPolicy.shouldRecord("http://example.com/a", privateTab = false, wasBlockedPage = false))
    }

    @Test
    fun blockedPageIsNeverRecorded() {
        assertFalse(HistoryPolicy.shouldRecord("https://doubleclick.net/x", privateTab = false, wasBlockedPage = true))
    }

    @Test
    fun privateTabIsNeverRecorded() {
        assertFalse(HistoryPolicy.shouldRecord("https://example.com/a", privateTab = true, wasBlockedPage = false))
    }

    @Test
    fun blockedPageInAPrivateTabIsStillNotRecorded() {
        assertFalse(HistoryPolicy.shouldRecord("https://doubleclick.net/x", privateTab = true, wasBlockedPage = true))
    }

    @Test
    fun onlyRealWebDocumentsAreRecorded() {
        // The old check was startsWith("http"), which also accepted "httpfoo".
        assertFalse(HistoryPolicy.shouldRecord("httpfoo://example.com", privateTab = false, wasBlockedPage = false))
        assertFalse(HistoryPolicy.shouldRecord("about:blank", privateTab = false, wasBlockedPage = false))
        assertFalse(HistoryPolicy.shouldRecord("data:text/html,x", privateTab = false, wasBlockedPage = false))
        assertFalse(HistoryPolicy.shouldRecord("ftp://example.com/x", privateTab = false, wasBlockedPage = false))
        assertFalse(HistoryPolicy.shouldRecord("", privateTab = false, wasBlockedPage = false))
    }
}
