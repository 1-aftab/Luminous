package com.luminous.browser.privacy

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edsuns.adblockclient.AdBlockClient
import io.github.edsuns.adblockclient.ResourceType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeAdblockEngineInstrumentedTest {
    @Test
    fun nativeEngineAppliesNetworkExceptionsAndCosmeticRules() {
        val filter = AdBlockClient("luminous-instrumented-test").apply {
            isGenericElementHidingEnabled = true
            loadBasicData(
                ("! Title: Luminous native engine test\n" +
                    "||ads.example^\n" +
                    "@@||ads.example/allowed^\n" +
                    "news.example##.ad-banner\n").toByteArray(Charsets.UTF_8),
                preserveRules = true
            )
        }

        assertTrue(filter.matches(
            "https://ads.example/pixel.js", "https://news.example/", ResourceType.SCRIPT
        ).shouldBlock)
        val exception = filter.matches(
            "https://ads.example/allowed/pixel.js", "https://news.example/", ResourceType.SCRIPT
        )
        assertFalse(exception.shouldBlock)
        assertTrue(exception.matchedExceptionRule != null)
        assertTrue(filter.getElementHidingSelectors("https://news.example/").orEmpty().contains(".ad-banner"))
    }
}
