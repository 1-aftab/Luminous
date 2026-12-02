package com.luminous.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsProviderTest {
    @Test
    fun allProvidersHaveAndroidPrivateDnsHostnamesAndStableIds() {
        assertEquals(6, DnsProvider.entries.size)
        assertEquals(DnsProvider.entries.size, DnsProvider.entries.map { it.id }.distinct().size)
        assertTrue(DnsProvider.entries.all {
            it.hostname.isNotBlank() && !it.hostname.contains("://") &&
                it.dohHost.isNotBlank() && it.dohPath == "/dns-query" &&
                it.bootstrapIpv4.matches(Regex("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}"))
        })
        assertTrue(DnsProvider.ADGUARD_FILTERING != DnsProvider.ADGUARD_UNFILTERED)
    }

    @Test
    fun unknownSavedProviderFallsBackToCloudflare() {
        assertEquals(DnsProvider.CLOUDFLARE, DnsProvider.fromId("unknown"))
        assertEquals(DnsProvider.QUAD9, DnsProvider.fromId("quad9"))
    }
}
