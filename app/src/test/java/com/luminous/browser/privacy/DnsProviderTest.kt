package com.luminous.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsProviderTest {
    @Test
    fun allProvidersHaveAndroidPrivateDnsHostnamesAndStableIds() {
        assertEquals(5, DnsProvider.entries.size)
        assertEquals(DnsProvider.entries.size, DnsProvider.entries.map { it.id }.distinct().size)
        assertTrue(DnsProvider.entries.all { it.hostname.isNotBlank() && !it.hostname.contains("://") })
    }

    @Test
    fun unknownSavedProviderFallsBackToCloudflare() {
        assertEquals(DnsProvider.CLOUDFLARE, DnsProvider.fromId("unknown"))
        assertEquals(DnsProvider.QUAD9, DnsProvider.fromId("quad9"))
    }
}
