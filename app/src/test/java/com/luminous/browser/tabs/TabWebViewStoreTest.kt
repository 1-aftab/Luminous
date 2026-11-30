package com.luminous.browser.tabs

import com.luminous.browser.ui.browser.PageHandle
import com.luminous.browser.ui.browser.TabWebViewStore
import com.luminous.browser.ui.tabs.BrowserTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The keep-alive policy, exercised with fake handles.
 *
 * The properties that matter are all identity and lifetime properties, which is exactly why they
 * are testable without a WebView:
 *  - selecting a resident tab returns *the same* handle → no reload, history and scroll survive;
 *  - the LRU evicts the least recently used page and never the one being opened;
 *  - every handle is destroyed exactly once, and only when it should be.
 */
class TabWebViewStoreTest {

    private class FakeHandle(
        override val tabId: Long,
        override val privateTab: Boolean
    ) : PageHandle {
        var destroyCount = 0
        var pauseCount = 0
        var resumeCount = 0

        override fun pausePage() { pauseCount++ }
        override fun resumePage() { resumeCount++ }
        override fun destroyPage() { destroyCount++ }
    }

    private class Harness(maxLive: Int = 3) {
        val created = mutableMapOf<Long, Int>()
        val evicted = mutableListOf<Long>()
        val handles = mutableMapOf<Long, FakeHandle>()

        val store = TabWebViewStore(
            maxLivePerPool = maxLive,
            onEvicted = { evicted += it },
            factory = { tab ->
                created[tab.id] = (created[tab.id] ?: 0) + 1
                FakeHandle(tab.id, tab.privateTab).also { handles[tab.id] = it }
            }
        )
    }

    private fun tab(id: Long, private: Boolean = false) =
        BrowserTab(id = id, url = "https://example.com/$id", privateTab = private)

    @Test
    fun obtainingTheSameTabTwiceReturnsTheSamePage() {
        val harness = Harness()
        val first = harness.store.obtain(tab(1))
        val second = harness.store.obtain(tab(1))
        assertSame("a resident tab must not be rebuilt", first, second)
        assertEquals(1, harness.created[1])
    }

    @Test
    fun switchingAwayAndBackKeepsTheSamePageAndHistory() {
        val harness = Harness(maxLive = 3)
        val a = harness.store.obtain(tab(1))
        harness.store.obtain(tab(2))
        val aAgain = harness.store.obtain(tab(1))
        assertSame(a, aAgain)
        assertEquals(1, harness.created[1])
        assertEquals(0, (a as FakeHandle).destroyCount)
    }

    @Test
    fun exceedingTheCapEvictsTheLeastRecentlyUsed() {
        val harness = Harness(maxLive = 2)
        harness.store.obtain(tab(1))
        harness.store.obtain(tab(2))
        harness.store.obtain(tab(3))
        assertEquals(listOf(1L), harness.evicted)
        assertEquals(listOf(2L, 3L), harness.store.residentIds(privateTab = false))
        assertEquals(1, harness.handles[1]?.destroyCount)
    }

    @Test
    fun recentlyUsedTabSurvivesEviction() {
        val harness = Harness(maxLive = 2)
        harness.store.obtain(tab(1))
        harness.store.obtain(tab(2))
        harness.store.obtain(tab(1)) // touch 1, so 2 becomes least recently used
        harness.store.obtain(tab(3))
        assertEquals(listOf(2L), harness.evicted)
        assertTrue(harness.store.residentIds(false).contains(1L))
    }

    @Test
    fun theTabBeingOpenedIsNeverItsOwnVictim() {
        val harness = Harness(maxLive = 1)
        harness.store.obtain(tab(1))
        val second = harness.store.obtain(tab(2))
        assertEquals(listOf(1L), harness.evicted)
        assertSame(second, harness.store.obtain(tab(2)))
        assertEquals(0, (second as FakeHandle).destroyCount)
    }

    @Test
    fun evictionDestroysExactlyOnce() {
        val harness = Harness(maxLive = 1)
        harness.store.obtain(tab(1))
        harness.store.obtain(tab(2))
        harness.store.obtain(tab(3))
        assertEquals(1, harness.handles[1]?.destroyCount)
        assertEquals(1, harness.handles[2]?.destroyCount)
        assertEquals(0, harness.handles[3]?.destroyCount)
    }

    @Test
    fun evictedTabIsReportedSoTheUiCanShowItWillReload() {
        val harness = Harness(maxLive = 1)
        harness.store.obtain(tab(1))
        harness.store.obtain(tab(2))
        assertEquals(listOf(1L), harness.evicted)
        assertNull(harness.store.resident(1, privateTab = false))
    }

    @Test
    fun releasingATabDestroysAndForgetsIt() {
        val harness = Harness()
        harness.store.obtain(tab(1))
        harness.store.release(1, privateTab = false)
        assertEquals(1, harness.handles[1]?.destroyCount)
        assertNull(harness.store.resident(1, privateTab = false))
        harness.store.release(1, privateTab = false) // idempotent
        assertEquals(1, harness.handles[1]?.destroyCount)
    }

    @Test
    fun releasingAnUnknownTabIsHarmless() {
        val harness = Harness()
        harness.store.release(404, privateTab = false)
        assertEquals(0, harness.store.residentCount(false))
    }

    @Test
    fun privateAndNormalPoolsAreIndependent() {
        val harness = Harness(maxLive = 3)
        harness.store.obtain(tab(1, private = false))
        harness.store.obtain(tab(1, private = true))
        assertEquals(1, harness.store.residentCount(false))
        assertEquals(1, harness.store.residentCount(true))
        assertNotSame(
            harness.store.resident(1, privateTab = false),
            harness.store.resident(1, privateTab = true)
        )
    }

    @Test
    fun leavingPrivateModeDestroysOnlyPrivatePages() {
        val harness = Harness()
        harness.store.obtain(tab(1, private = false))
        harness.store.obtain(tab(2, private = true))
        harness.store.obtain(tab(3, private = true))
        harness.store.releasePool(privateTab = true)
        assertEquals(1, harness.handles[2]?.destroyCount)
        assertEquals(1, harness.handles[3]?.destroyCount)
        assertEquals(0, harness.handles[1]?.destroyCount)
        assertEquals(0, harness.store.residentCount(true))
        assertEquals(1, harness.store.residentCount(false))
    }

    @Test
    fun releasingEverythingDestroysBothPools() {
        val harness = Harness()
        harness.store.obtain(tab(1, private = false))
        harness.store.obtain(tab(2, private = true))
        harness.store.releaseAll()
        assertEquals(1, harness.handles[1]?.destroyCount)
        assertEquals(1, harness.handles[2]?.destroyCount)
        assertEquals(0, harness.store.residentCount(false))
        assertEquals(0, harness.store.residentCount(true))
        harness.store.releaseAll() // idempotent
        assertEquals(1, harness.handles[1]?.destroyCount)
    }

    @Test
    fun pauseAndResumeAreForwardedToTheResidentPage() {
        val harness = Harness()
        harness.store.obtain(tab(1))
        val handle = harness.store.resident(1, privateTab = false) as FakeHandle
        handle.pausePage()
        handle.resumePage()
        assertEquals(1, handle.pauseCount)
        assertEquals(1, handle.resumeCount)
    }

    @Test
    fun pauseAllReachesEveryResidentPage() {
        val harness = Harness()
        harness.store.obtain(tab(1))
        harness.store.obtain(tab(2))
        harness.store.pauseAll()
        assertEquals(1, harness.handles[1]?.pauseCount)
        assertEquals(1, harness.handles[2]?.pauseCount)
    }

    @Test
    fun keepAliveCapIsThreeOnPhonesAndFiveOnTablets() {
        assertEquals(3, TabWebViewStore.defaultMaxLive(smallestScreenWidthDp = 360))
        assertEquals(3, TabWebViewStore.defaultMaxLive(smallestScreenWidthDp = 599))
        assertEquals(5, TabWebViewStore.defaultMaxLive(smallestScreenWidthDp = 600))
        assertEquals(5, TabWebViewStore.defaultMaxLive(smallestScreenWidthDp = 900))
    }
}
