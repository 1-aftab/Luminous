package com.luminous.browser.privacy

import io.github.edsuns.adblockclient.ResourceType
import org.junit.Assert.assertEquals
import org.junit.Test

class AdblockNetworkRuleTest {
    @Test
    fun destinationHeaderMapsCommonWebResourceTypes() {
        assertEquals(ResourceType.SCRIPT, AdblockResourceTypes.from(false, "/resource", null, "script"))
        assertEquals(ResourceType.IMAGE, AdblockResourceTypes.from(false, "/resource", null, "image"))
        assertEquals(ResourceType.SUBDOCUMENT, AdblockResourceTypes.from(false, "/resource", null, "iframe"))
        assertEquals(ResourceType.XMLHTTPREQUEST, AdblockResourceTypes.from(false, "/resource", null, "empty"))
    }

    @Test
    fun acceptAndPathAreFallbacksWhenDestinationIsMissing() {
        assertEquals(ResourceType.CSS, AdblockResourceTypes.from(false, "/file", "text/css,*/*", null))
        assertEquals(ResourceType.FONT, AdblockResourceTypes.from(false, "/site.woff2", null, null))
        assertEquals(ResourceType.DOCUMENT, AdblockResourceTypes.from(true, "/", null, null))
    }
}
