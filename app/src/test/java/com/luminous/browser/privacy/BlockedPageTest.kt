package com.luminous.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page served instead of a blank document.
 *
 * Two things are non-negotiable and therefore asserted: the page cannot execute anything, and it
 * cannot fetch anything — including from the origin that was just blocked.
 */
class BlockedPageTest {

    private val page = BlockedPage.html("https://ads.example/track?x=1", "ads.example")

    @Test
    fun pageHasNoScriptsAtAll() {
        val html = page.lowercase()
        assertFalse("block page must not contain scripts", html.contains("<script"))
        assertFalse(html.contains("javascript:"))
        assertFalse(html.contains("onload="))
        assertFalse(html.contains("onerror="))
    }

    @Test
    fun pageLoadsNoSubresources() {
        val html = page.lowercase()
        listOf("<img", "<link", "<iframe", "<video", "<audio", "<object", "<embed", "src=", "href=", "@import", "url(")
            .forEach { marker ->
                assertFalse("block page must not reference $marker", html.contains(marker))
            }
    }

    @Test
    fun pageContainsNoUrlAtAllWhenTheHostIsKnown() {
        // Nothing to navigate to and nothing to fetch: no scheme reference survives.
        assertFalse(page.contains("://"))
        assertTrue(page.contains("ads.example"))
    }

    @Test
    fun pageUsesTheSelectedMonochromeTheme() {
        val white = BlockedPage.html("https://ads.example/", "ads.example", blackTheme = false)
        val black = BlockedPage.html("https://ads.example/", "ads.example", blackTheme = true)
        assertTrue(white.contains("color-scheme:light"))
        assertTrue(white.contains("background:#FFFFFF"))
        assertTrue(black.contains("color-scheme:dark"))
        assertTrue(black.contains("background:#000000"))
        assertFalse(white.contains("#D3B47B"))
        assertFalse(black.contains("#D3B47B"))
    }

    @Test
    fun pageIsSelfContainedWithADeclaredCsp() {
        assertTrue(page.contains("default-src 'none'"))
        assertTrue(page.contains("style-src 'unsafe-inline'"))
        assertFalse("no external stylesheet may be referenced", page.contains("stylesheet"))
    }

    @Test
    fun titleIsWhatTheTabWillShow() {
        assertTrue(page.contains("<title>${BlockedPage.TITLE}</title>"))
        assertEquals("Blocked by Luminous", BlockedPage.TITLE)
    }

    @Test
    fun pageExplainsWhatHappenedWithoutClaimingMore() {
        assertTrue(page.contains("This page was blocked."))
        assertTrue(page.contains("built-in ad and tracker list"))
        assertTrue(page.contains("Nothing was requested from that site."))
    }

    @Test
    fun requestedUrlIsEscapedWhenItIsUsedAsTheDisplayText() {
        val hostile = BlockedPage.html("https://x.example/?q=<script>alert('x')</script>", host = "")
        assertFalse("markup from the URL must never be inserted as markup", hostile.contains("<script"))
        assertTrue(hostile.contains("&lt;script&gt;"))
        assertTrue(hostile.contains("&#39;"))
    }

    @Test
    fun escapingCoversEveryDangerousCharacter() {
        assertEquals("&lt;&amp;&gt;&quot;&#39;", BlockedPage.escape("<&>\"'"))
        assertEquals("plain text", BlockedPage.escape("plain text"))
    }

    @Test
    fun longDisplayTargetsAreTruncated() {
        val long = "a".repeat(400)
        val shown = BlockedPage.displayTarget(long, host = "")
        assertEquals(121, shown.length)
        assertTrue(shown.endsWith("…"))
    }

    @Test
    fun blankHostFallsBackToTheUrl() {
        assertEquals(
            "https://ads.example/x",
            BlockedPage.displayTarget("https://ads.example/x", host = "")
        )
        assertEquals("ads.example", BlockedPage.displayTarget("https://ads.example/x", host = "ads.example"))
    }
}
