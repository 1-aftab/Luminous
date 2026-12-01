package com.luminous.browser.privacy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdblockNetworkRuleTest {
    @Test
    fun domainAnchorAndResourceAndPartyOptionsAreApplied() {
        val rule = NetworkRule.parse("||ads.example^\$script,third-party")
        assertNotNull(rule)
        assertTrue(rule!!.matches("https://ads.example/banner.js", "ads.example", "news.example", RequestType.SCRIPT))
        assertFalse(rule.matches("https://ads.example/banner.js", "ads.example", "ads.example", RequestType.SCRIPT))
        assertFalse(rule.matches("https://ads.example/banner.png", "ads.example", "news.example", RequestType.IMAGE))
    }

    @Test
    fun separatorDoesNotMatchInsideAnotherHostname() {
        val rule = NetworkRule.parse("||ads.example^")!!
        assertTrue(rule.matches("https://ads.example/pixel", "ads.example", "publisher.test", null))
        assertFalse(rule.matches("https://ads.example.attacker.test/pixel", "ads.example.attacker.test", "publisher.test", null))
    }

    @Test
    fun domainOptionUsesTheRequestingPageAndHonorsExclusions() {
        val rule = NetworkRule.parse("||tracker.example^\$script,domain=publisher.test|~shop.publisher.test")!!
        assertTrue(rule.matches("https://tracker.example/x.js", "tracker.example", "publisher.test", RequestType.SCRIPT))
        assertFalse(rule.matches("https://tracker.example/x.js", "tracker.example", "shop.publisher.test", RequestType.SCRIPT))
        assertFalse(rule.matches("https://tracker.example/x.js", "tracker.example", "other.test", RequestType.SCRIPT))
    }

    @Test
    fun exceptionRuleIsMarkedAndMatchesItsUrl() {
        val rule = NetworkRule.parse("@@||cdn.publisher.test^\$image")!!
        assertTrue(rule.exception)
        assertTrue(rule.matches("https://cdn.publisher.test/logo.png", "cdn.publisher.test", "publisher.test", RequestType.IMAGE))
        assertFalse(rule.matches("https://cdn.publisher.test/app.js", "cdn.publisher.test", "publisher.test", RequestType.SCRIPT))
    }

    @Test
    fun importantFlagIsPreservedForWhitelistPrecedence() {
        val rule = NetworkRule.parse("||ads.example^\$script,important")
        assertNotNull(rule)
        assertTrue(rule!!.important)
    }

    @Test
    fun unsupportedTransformRulesAreSkippedInsteadOfMisapplied() {
        assertTrue(NetworkRule.parse("||example.test^\$script") != null)
        assertTrue(NetworkRule.parse("||example.test^\$script,redirect=empty") == null)
        assertTrue(NetworkRule.parse("||example.test^\$removeparam=utm_source") == null)
    }
}
