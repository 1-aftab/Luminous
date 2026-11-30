package com.luminous.browser.tabs

import com.luminous.browser.ui.tabs.BrowserTab
import com.luminous.browser.ui.tabs.SavedTabs
import com.luminous.browser.ui.tabs.TabState
import com.luminous.browser.ui.tabs.TabStateCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What survives process death. The privacy-relevant rule is the first test: a private tab's URL
 * must never be written to saved state.
 */
class TabStateCodecTest {

    private val normalA = BrowserTab(id = 1, url = "https://a.example/", title = "A")
    private val privateB = BrowserTab(id = 2, url = "https://private.example/", title = "B", privateTab = true)
    private val normalC = BrowserTab(id = 3, url = null, title = "New tab")

    @Test
    fun privateTabsAreNeverPersisted() {
        val saved = TabStateCodec.encode(TabState(listOf(normalA, privateB, normalC), activeId = 3))
        assertEquals(listOf(1L, 3L), saved.ids)
        assertFalse(saved.urls.any { it.contains("private.example") })
        assertFalse(saved.titles.contains("B"))
    }

    @Test
    fun activeIdFallsBackWhenTheActiveTabIsPrivate() {
        val saved = TabStateCodec.encode(TabState(listOf(normalA, privateB), activeId = 2))
        assertEquals(1L, saved.activeId)
    }

    @Test
    fun roundTripPreservesOrderUrlsTitlesAndActiveTab() {
        val original = TabState(listOf(normalA, normalC), activeId = 3)
        val restored = TabStateCodec.decode(TabStateCodec.encode(original))
        assertEquals(listOf(1L, 3L), restored.tabs.map { it.id })
        assertEquals(listOf("https://a.example/", null), restored.tabs.map { it.url })
        assertEquals(listOf("A", BrowserTab.DEFAULT_TITLE), restored.tabs.map { it.title })
        assertEquals(3L, restored.activeId)
    }

    @Test
    fun restoredTabsAreNeverMarkedLoaded() {
        // Their WebViews died with the process, so they must reload rather than claim to be live.
        val restored = TabStateCodec.decode(TabStateCodec.encode(TabState(listOf(normalA), activeId = 1)))
        assertFalse(restored.tabs.first().loaded)
    }

    @Test
    fun restoredTabsAreNeverPrivate() {
        val restored = TabStateCodec.decode(
            SavedTabs(ids = listOf(5L), urls = listOf("https://x.example/"), titles = listOf("X"), activeId = 5)
        )
        assertFalse(restored.tabs.first().privateTab)
    }

    @Test
    fun emptyOrMissingDataFallsBackToOneBlankTab() {
        assertTrue(TabStateCodec.decode(null).tabs.size == 1)
        assertTrue(TabStateCodec.decode(SavedTabs(emptyList(), emptyList(), emptyList(), 0L)).tabs.size == 1)
        assertNull(TabStateCodec.decode(null).active.url)
    }

    @Test
    fun mismatchedListsAreTruncatedInsteadOfCrashing() {
        val restored = TabStateCodec.decode(
            SavedTabs(
                ids = listOf(1L, 2L),
                urls = listOf("https://one.example/"),
                titles = listOf("one", "two"),
                activeId = 2L
            )
        )
        assertEquals(1, restored.tabs.size)
        assertEquals(restored.tabs.first().id, restored.activeId)
    }

    @Test
    fun blankUrlRestoresAsStartPageAndBlankTitleGetsDefault() {
        val restored = TabStateCodec.decode(
            SavedTabs(ids = listOf(9L), urls = listOf(""), titles = listOf(""), activeId = 9L)
        )
        assertTrue(restored.tabs.first().showsStartPage)
        assertEquals(BrowserTab.DEFAULT_TITLE, restored.tabs.first().title)
    }

    @Test
    fun unknownActiveIdFallsBackToFirstRestorableTab() {
        val restored = TabStateCodec.decode(
            SavedTabs(
                ids = listOf(4L, 6L),
                urls = listOf("https://x.example/", "https://y.example/"),
                titles = listOf("x", "y"),
                activeId = 99L
            )
        )
        assertEquals(4L, restored.activeId)
    }
}
