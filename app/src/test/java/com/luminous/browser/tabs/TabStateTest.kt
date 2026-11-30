package com.luminous.browser.tabs

import com.luminous.browser.ui.tabs.BrowserTab
import com.luminous.browser.ui.tabs.TabState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tab behaviour as pure data. These are the tests that would have caught the old implementation's
 * `var`-field mutation and its silent state loss: every operation here returns a new state, and
 * switching tabs can never alter another tab's data.
 */
class TabStateTest {

    private fun state(vararg tabs: BrowserTab, active: Long): TabState =
        TabState(tabs = tabs.toList(), activeId = active)

    private fun tab(id: Long, url: String? = "https://example.com/$id", private: Boolean = false) =
        BrowserTab(id = id, url = url, title = "Tab $id", privateTab = private)

    @Test
    fun freshStateHasOneActiveTabWithNoUrl() {
        val fresh = TabState.fresh()
        assertEquals(1, fresh.tabs.size)
        assertEquals(fresh.tabs.first().id, fresh.activeId)
        assertTrue(fresh.active.showsStartPage)
    }

    @Test
    fun addAppendsAndActivates() {
        val state = state(tab(1), active = 1).add(tab(2))
        assertEquals(listOf(1L, 2L), state.tabs.map { it.id })
        assertEquals(2L, state.activeId)
    }

    @Test
    fun activateUnknownIdIsIgnored() {
        val original = state(tab(1), tab(2), active = 1)
        assertSame(original, original.activate(99))
    }

    @Test
    fun activateKeepsOtherTabsUntouched() {
        val original = state(tab(1), tab(2), active = 1)
        val switched = original.activate(2)
        assertEquals(2L, switched.activeId)
        assertEquals(original.tabs, switched.tabs)
    }

    @Test
    fun switchingBackAndForthNeverLosesPerTabData() {
        val a = tab(1, "https://a.example/page")
        val b = tab(2, "https://b.example/page", private = true)
        var state = state(a, b, active = 1)
        state = state.activate(2)
        state = state.activate(1)
        assertEquals("https://a.example/page", state.tabById(1)?.url)
        assertEquals("https://b.example/page", state.tabById(2)?.url)
        assertTrue(state.tabById(2)!!.privateTab)
        assertFalse(state.active.privateTab)
    }

    @Test
    fun replaceOnlyTouchesTheMatchingTab() {
        val state = state(tab(1), tab(2), active = 1)
            .replace(tab(2).copy(title = "renamed", canGoBack = true))
        assertEquals("Tab 1", state.tabById(1)?.title)
        assertEquals("renamed", state.tabById(2)?.title)
        assertTrue(state.tabById(2)!!.canGoBack)
    }

    @Test
    fun replaceUnknownIdIsIgnored() {
        val state = state(tab(1), active = 1)
        assertSame(state, state.replace(tab(99)))
    }

    @Test
    fun closingInactiveTabKeepsActiveTab() {
        val state = state(tab(1), tab(2), tab(3), active = 3).close(1)
        assertEquals(listOf(2L, 3L), state.tabs.map { it.id })
        assertEquals(3L, state.activeId)
    }

    @Test
    fun closingActiveTabActivatesLeftNeighbour() {
        val state = state(tab(1), tab(2), tab(3), active = 3).close(3)
        assertEquals(2L, state.activeId)
        assertEquals(listOf(1L, 2L), state.tabs.map { it.id })
    }

    @Test
    fun closingFirstActiveTabFallsBackToTheNewFirstTab() {
        val state = state(tab(1), tab(2), active = 1).close(1)
        assertEquals(2L, state.activeId)
        assertEquals(1, state.tabs.size)
    }

    @Test
    fun closingTheLastTabLeavesOneFreshNonPrivateTab() {
        val state = state(tab(7, private = true), active = 7).close(7)
        assertEquals(1, state.tabs.size)
        assertNotEquals(7L, state.tabs.first().id)
        assertFalse("a fresh tab must not inherit private mode", state.tabs.first().privateTab)
        assertTrue(state.tabs.first().showsStartPage)
        assertEquals(state.tabs.first().id, state.activeId)
    }

    @Test
    fun closingUnknownIdIsIgnored() {
        val state = state(tab(1), active = 1)
        assertSame(state, state.close(42))
    }

    @Test
    fun residentSetDrivesLoadedFlags() {
        val state = state(tab(1), tab(2), tab(3), active = 1).withResident(setOf(1L, 3L))
        assertTrue(state.tabById(1)!!.loaded)
        assertFalse(state.tabById(2)!!.loaded)
        assertTrue(state.tabById(3)!!.loaded)
    }

    @Test
    fun markingOneTabUnloadedLeavesTheOthers() {
        val loaded = state(tab(1), tab(2), active = 1).withResident(setOf(1L, 2L))
        val after = loaded.markLoaded(2, false)
        assertTrue(after.tabById(1)!!.loaded)
        assertFalse(after.tabById(2)!!.loaded)
    }

    @Test
    fun newIdsNeverCollideWithExistingOnes() {
        val state = state(tab(1), tab(5), active = 1)
        assertEquals(6L, BrowserTab.nextId(state.tabs))
    }

    @Test
    fun historyFlagsAreIndependentPerTab() {
        val state = state(tab(1), tab(2), active = 1)
            .updateTab(1) { it.copy(canGoBack = true, canGoForward = false) }
            .updateTab(2) { it.copy(canGoBack = false, canGoForward = true) }
        assertTrue(state.tabById(1)!!.canGoBack)
        assertFalse(state.tabById(1)!!.canGoForward)
        assertFalse(state.tabById(2)!!.canGoBack)
        assertTrue(state.tabById(2)!!.canGoForward)
    }
}
