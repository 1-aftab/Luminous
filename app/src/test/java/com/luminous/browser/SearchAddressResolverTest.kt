package com.luminous.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchAddressResolverTest {
    @Test fun searchesWithSelectedEngine() {
        assertEquals("https://www.google.com/search?q=purple+sky", resolveUrl("purple sky", "Google"))
        assertEquals("https://search.brave.com/search?q=privacy", resolveUrl("privacy", "Brave Search"))
    }

    @Test fun treatsHostAndExplicitSchemesAsAddresses() {
        assertEquals("https://example.com", resolveUrl("example.com", "DuckDuckGo"))
        assertEquals("http://example.com/path", resolveUrl("http://example.com/path", "Google"))
        assertEquals("https://duckduckgo.com/?q=javascript%3Aalert%281%29", resolveUrl("javascript:alert(1)", "DuckDuckGo"))
    }
}
