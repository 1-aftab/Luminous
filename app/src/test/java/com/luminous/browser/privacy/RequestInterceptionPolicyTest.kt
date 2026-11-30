package com.luminous.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The decision that used to be missing.
 *
 * `shouldInterceptRequest` cannot be unit tested (it needs a live WebView), so the decision it
 * makes lives in a pure function. These tests are the regression barrier for the defect where a
 * blocked top-level navigation returned an empty 204 and rendered a blank page.
 */
class RequestInterceptionPolicyTest {

    /** Stands in for the engine; the real engine is untouched by this step. */
    private val engine: (String) -> Boolean = { url ->
        url.contains("doubleclick.net") || url.contains("google-analytics.com")
    }

    private fun decide(
        url: String?,
        mainFrame: Boolean = false,
        method: String? = "GET"
    ): InterceptOutcome = RequestInterceptionPolicy.decide(url, mainFrame, method, engine)

    // ---- blocked top-level navigation -------------------------------------------------------

    @Test
    fun blockedMainFrameProducesABlockedNavigationNotAnEmptySubresource() {
        val outcome = decide("https://doubleclick.net/redirect", mainFrame = true)
        assertEquals(
            InterceptOutcome.BlockMainFrame("https://doubleclick.net/redirect", "doubleclick.net"),
            outcome
        )
        assertFalse(
            "a blocked top-level navigation must never be answered as a subresource",
            outcome is InterceptOutcome.BlockSubresource
        )
    }

    @Test
    fun blockedMainFrameKeepsTheSubdomainForDisplay() {
        val outcome = decide("https://ad.doubleclick.net/pixel?a=1", mainFrame = true)
        assertTrue(outcome is InterceptOutcome.BlockMainFrame)
        assertEquals("ad.doubleclick.net", (outcome as InterceptOutcome.BlockMainFrame).host)
    }

    @Test
    fun redirectHopIntoTrackerIsHandledAsBlockedTopLevelNavigation() {
        // WebView reports each redirect hop as a main-frame request, so a 302 into a tracker is
        // caught here — the destination is never loaded, and nothing needs to loop.
        val outcome = decide("https://google-analytics.com/collect", mainFrame = true)
        assertTrue(outcome is InterceptOutcome.BlockMainFrame)
    }

    // ---- allowed navigation ------------------------------------------------------------------

    @Test
    fun allowedMainFrameIsLeftToWebView() {
        assertEquals(InterceptOutcome.Allow, decide("https://example.com/article", mainFrame = true))
    }

    @Test
    fun allowedSubresourceIsLeftToWebView() {
        assertEquals(InterceptOutcome.Allow, decide("https://example.com/app.js"))
    }

    @Test
    fun engineSeesTheUrlUnchanged() {
        var seen: String? = null
        RequestInterceptionPolicy.decide(
            "https://example.com/a?b=c%20d#frag",
            isForMainFrame = true,
            method = "GET",
            shouldBlock = { seen = it; false }
        )
        assertEquals("https://example.com/a?b=c%20d#frag", seen)
    }

    // ---- blocked subresource (behaviour preserved from step 1) -------------------------------

    @Test
    fun blockedSubresourceStillUsesTheInvisibleBlock() {
        assertEquals(
            InterceptOutcome.BlockSubresource,
            decide("https://doubleclick.net/ad.js", mainFrame = false)
        )
    }

    @Test
    fun subresourceAndMainFrameShareOneDecisionSource() {
        val url = "https://doubleclick.net/x"
        assertEquals(InterceptOutcome.BlockSubresource, decide(url, mainFrame = false))
        assertTrue(decide(url, mainFrame = true) is InterceptOutcome.BlockMainFrame)
    }

    // ---- requests we must never fabricate a response for -------------------------------------

    @Test
    fun postNavigationsAreNeverBlockedSynthetically() {
        // WebView does not intercept POST; answering one would look like a submission that worked.
        assertEquals(
            InterceptOutcome.Allow,
            decide("https://doubleclick.net/submit", mainFrame = true, method = "POST")
        )
    }

    @Test
    fun lowercaseGetIsTreatedAsGet() {
        assertTrue(decide("https://doubleclick.net/x", mainFrame = true, method = "get") is InterceptOutcome.BlockMainFrame)
    }

    @Test
    fun absentMethodIsTreatedAsGet() {
        assertTrue(decide("https://doubleclick.net/x", mainFrame = true, method = null) is InterceptOutcome.BlockMainFrame)
    }

    // ---- malformed input ---------------------------------------------------------------------

    @Test
    fun blankOrNullUrlsAreAllowed() {
        assertEquals(InterceptOutcome.Allow, decide(null, mainFrame = true))
        assertEquals(InterceptOutcome.Allow, decide("", mainFrame = true))
        assertEquals(InterceptOutcome.Allow, decide("    ", mainFrame = true))
    }

    @Test
    fun unusualSchemesAreAllowedBecauseTheyCarryNoHost() {
        assertEquals(InterceptOutcome.Allow, decide("about:blank", mainFrame = true))
        assertEquals(InterceptOutcome.Allow, decide("data:text/html,<b>x</b>", mainFrame = true))
    }

    @Test
    fun trimmedUrlIsUsedForTheDecision() {
        assertEquals(
            InterceptOutcome.BlockMainFrame("https://doubleclick.net/x", "doubleclick.net"),
            decide("  https://doubleclick.net/x  ", mainFrame = true)
        )
    }

    // ---- host extraction (display only) ------------------------------------------------------

    @Test
    fun hostExtractionHandlesTheShapesWebViewSends() {
        assertEquals("example.com", hostOf("https://example.com/path"))
        assertEquals("example.com", hostOf("https://Example.COM:8443/path"))
        assertEquals("example.com", hostOf("https://user:secret@example.com/path"))
        assertEquals("example.com", hostOf("https://example.com./trailing-dot"))
        assertEquals("example.com", hostOf("example.com/no-scheme"))
        assertEquals("[::1]", hostOf("http://[::1]:8080/x"))
        assertEquals("", hostOf(""))
        assertEquals("", hostOf("https://"))
        assertEquals("", hostOf("about:blank"))
    }

    @Test
    fun hostExtractionReturnsEmptyRatherThanGuessingForJunk() {
        assertEquals("", hostOf("https:///nohost"))
        assertEquals("", hostOf("   "))
    }
}
