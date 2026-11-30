package com.luminous.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression suite for the combined address/search field.
 *
 * This is the only navigation logic that can be exercised without a device, so it is covered
 * exhaustively: every supported engine, every input shape, and the scheme trap that used to
 * produce `https://ftp://example.com`.
 */
class SearchAddressResolverTest {

    // ---- explicit web addresses -------------------------------------------------------------

    @Test
    fun keepsExplicitHttpAndHttpsAddresses() {
        assertEquals("http://example.com/path", resolveUrl("http://example.com/path", "Google"))
        assertEquals("https://example.com/a?b=c#d", resolveUrl("https://example.com/a?b=c#d", "Bing"))
    }

    @Test
    fun acceptsUppercaseAndMixedCaseSchemes() {
        assertEquals("HTTPS://Example.COM/x", resolveUrl("HTTPS://Example.COM/x", "DuckDuckGo"))
        assertEquals("Http://example.com", resolveUrl("Http://example.com", "DuckDuckGo"))
    }

    @Test
    fun trimsSurroundingWhitespace() {
        assertEquals("https://example.com", resolveUrl("   example.com   ", "Google"))
        assertEquals("https://duckduckgo.com/?q=privacy", resolveUrl("\tprivacy\n", "DuckDuckGo"))
    }

    // ---- bare hostnames ---------------------------------------------------------------------

    @Test
    fun treatsHostShapedInputAsAnAddress() {
        assertEquals("https://example.com", resolveUrl("example.com", "DuckDuckGo"))
        assertEquals("https://example.com/deep/path", resolveUrl("example.com/deep/path", "Google"))
        assertEquals("https://sub.domain.co.uk", resolveUrl("sub.domain.co.uk", "Bing"))
        assertEquals("https://192.168.1.1:8080/admin", resolveUrl("192.168.1.1:8080/admin", "Google"))
    }

    @Test
    fun keepsHostPortAddressesOutOfTheSearchPath() {
        // A colon is not a scheme here: "example" contains no dot before it.
        assertEquals("https://example.com:8443/login", resolveUrl("example.com:8443/login", "Google"))
    }

    // ---- searches ---------------------------------------------------------------------------

    @Test
    fun searchesPlainTextWithTheSelectedEngine() {
        assertEquals("https://duckduckgo.com/?q=purple+sky", resolveUrl("purple sky", "DuckDuckGo"))
        assertEquals("https://www.google.com/search?q=purple+sky", resolveUrl("purple sky", "Google"))
        assertEquals("https://www.bing.com/search?q=purple+sky", resolveUrl("purple sky", "Bing"))
        assertEquals("https://search.brave.com/search?q=purple+sky", resolveUrl("purple sky", "Brave Search"))
    }

    @Test
    fun fallsBackToDuckDuckGoForAnUnknownEngine() {
        assertEquals("https://duckduckgo.com/?q=hello", resolveUrl("hello", "SomeRemovedEngine"))
    }

    @Test
    fun encodesSpecialCharacters() {
        assertEquals("https://duckduckgo.com/?q=a%26b%3Dc", resolveUrl("a&b=c", "DuckDuckGo"))
        assertEquals("https://search.brave.com/search?q=caf%C3%A9", resolveUrl("café", "Brave Search"))
    }

    // ---- non-web schemes must never become web addresses -------------------------------------

    @Test
    fun neverBuildsAnAddressFromANonWebScheme() {
        // Regression: "https://" + "ftp://example.com" used to be returned verbatim.
        assertEquals("https://duckduckgo.com/?q=ftp%3A%2F%2Fexample.com", resolveUrl("ftp://example.com", "DuckDuckGo"))
        assertTrue(resolveUrl("ftp://example.com/file", "Google").startsWith("https://www.google.com/search?q="))
        assertTrue(resolveUrl("mailto:someone@example.com", "Google").startsWith("https://www.google.com/search?q="))
        assertTrue(resolveUrl("javascript:alert(1)", "DuckDuckGo").startsWith("https://duckduckgo.com/?q="))
        assertTrue(resolveUrl("data:text/html,<b>x</b>", "Google").startsWith("https://www.google.com/search?q="))
        assertTrue(resolveUrl("intent://scan/#Intent;scheme=zxing;end", "Google").startsWith("https://www.google.com/search?q="))
        assertTrue(resolveUrl("file:///etc/passwd", "Google").startsWith("https://www.google.com/search?q="))
    }

    @Test
    fun neverReturnsANonWebScheme() {
        val suspicious = listOf(
            "ftp://example.com",
            "mailto:a@example.com",
            "javascript:alert(1)",
            "data:text/html,x",
            "file:///data/local/tmp",
            "blob:https://example.com/uuid",
            "about:blank"
        )
        suspicious.forEach { input ->
            val resolved = resolveUrl(input, "DuckDuckGo")
            assertTrue("$input resolved to $resolved", resolved.startsWith("https://"))
        }
    }

    // ---- degenerate input --------------------------------------------------------------------

    @Test
    fun emptyInputResolvesToNothingRatherThanASearch() {
        // Callers guard against blank input; returning "" makes that contract explicit.
        assertEquals("", resolveUrl("", "Google"))
        assertEquals("", resolveUrl("     ", "Google"))
    }

    @Test
    fun singleWordsBecomeSearchesNotHosts() {
        assertEquals("https://www.google.com/search?q=localhost", resolveUrl("localhost", "Google"))
    }
}
