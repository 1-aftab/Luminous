package com.luminous.browser.privacy

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch

/**
 * The counters that used to be `@Volatile var` + `++`.
 *
 * These tests cover the four things that were wrong with that: lost updates under concurrency,
 * wrong classification, no reset, and no way for Compose to observe a change.
 */
class BlockingStatsTest {

    private val stats = BlockingStats()

    // ---- classification ---------------------------------------------------------------------

    @Test
    fun startsAtZero() {
        assertEquals(BlockingCounts.EMPTY, stats.normal.value)
        assertEquals(BlockingCounts.EMPTY, stats.privateBrowsing.value)
        assertEquals(0, stats.normal.value.total)
    }

    @Test
    fun adSubresourceFillsExactlyOneCell() {
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        val counts = stats.normal.value
        assertEquals(1, counts.adSubresources)
        assertEquals(0, counts.adNavigations)
        assertEquals(0, counts.trackerSubresources)
        assertEquals(0, counts.trackerNavigations)
    }

    @Test
    fun blockedNavigationIsCountedApartFromSubresources() {
        stats.record(BlockCategory.AD, BlockedKind.NAVIGATION, inPrivateTab = false)
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        val counts = stats.normal.value
        assertEquals(1, counts.adNavigations)
        assertEquals(1, counts.adSubresources)
        assertEquals(2, counts.ads)
        assertEquals(1, counts.navigations)
        assertEquals(1, counts.subresources)
        assertEquals(2, counts.total)
    }

    @Test
    fun adsAndTrackersAreCountedSeparately() {
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        stats.record(BlockCategory.TRACKER, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        stats.record(BlockCategory.TRACKER, BlockedKind.NAVIGATION, inPrivateTab = false)
        val counts = stats.normal.value
        assertEquals(1, counts.ads)
        assertEquals(2, counts.trackers)
        assertEquals(3, counts.total)
    }

    @Test
    fun nothingIsCountedWhenNoCategoryMatched() {
        // An allowed request never produces a block; this is the guard behind that.
        stats.record(BlockCategory.NONE, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        stats.record(BlockCategory.NONE, BlockedKind.NAVIGATION, inPrivateTab = true)
        assertEquals(BlockingCounts.EMPTY, stats.normal.value)
        assertEquals(BlockingCounts.EMPTY, stats.privateBrowsing.value)
    }

    // ---- the counting rule the interception path applies -------------------------------------

    @Test
    fun allowedOutcomeHasNothingToCount() {
        val allowed = RequestInterceptionPolicy.decide(
            url = "https://example.com/article",
            isForMainFrame = true,
            method = "GET",
            shouldBlock = { false }
        )
        assertNull(countingKindFor(allowed))
    }

    @Test
    fun blockedSubresourceCountsAsASubresource() {
        assertEquals(BlockedKind.SUBRESOURCE, countingKindFor(InterceptOutcome.BlockSubresource))
    }

    @Test
    fun blockedMainFrameCountsAsANavigation() {
        assertEquals(
            BlockedKind.NAVIGATION,
            countingKindFor(InterceptOutcome.BlockMainFrame("https://ads.example/x", "ads.example"))
        )
    }

    // ---- privacy buckets ---------------------------------------------------------------------

    @Test
    fun privateBlocksNeverReachTheNormalCounts() {
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = true)
        stats.record(BlockCategory.TRACKER, BlockedKind.NAVIGATION, inPrivateTab = true)
        assertEquals(BlockingCounts.EMPTY, stats.normal.value)
        assertEquals(2, stats.privateBrowsing.value.total)
    }

    @Test
    fun normalBlocksNeverReachThePrivateCounts() {
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        assertEquals(BlockingCounts.EMPTY, stats.privateBrowsing.value)
        assertEquals(1, stats.normal.value.total)
    }

    @Test
    fun clearPrivateKeepsNormalCounts() {
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = true)
        stats.clearPrivate()
        assertEquals(BlockingCounts.EMPTY, stats.privateBrowsing.value)
        assertEquals(1, stats.normal.value.total)
    }

    @Test
    fun resetSessionZeroesBothBuckets() {
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        stats.record(BlockCategory.TRACKER, BlockedKind.NAVIGATION, inPrivateTab = true)
        stats.resetSession()
        assertEquals(BlockingCounts.EMPTY, stats.normal.value)
        assertEquals(BlockingCounts.EMPTY, stats.privateBrowsing.value)
        // and the counters keep working afterwards
        stats.record(BlockCategory.TRACKER, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        assertEquals(1, stats.normal.value.trackers)
    }

    @Test
    fun forModeChoosesTheBucketTheUserIsLookingAt() {
        assertSame(stats.normal, stats.forMode(privateTab = false))
        assertSame(stats.privateBrowsing, stats.forMode(privateTab = true))
    }

    @Test
    fun snapshotsAreImmutableSoOlderReadersNeverChange() {
        val before = stats.normal.value
        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        assertEquals(0, before.total)
        assertEquals(1, stats.normal.value.total)
    }

    // ---- concurrency -------------------------------------------------------------------------

    @Test
    fun concurrentInterceptionsLoseNoUpdates() {
        val threads = 8
        val perThread = 500
        val start = CountDownLatch(1)
        val workers = (0 until threads).map { worker ->
            Thread {
                start.await()
                repeat(perThread) { index ->
                    val category = if ((worker + index) % 2 == 0) BlockCategory.AD else BlockCategory.TRACKER
                    val kind = if ((worker + index) % 3 == 0) BlockedKind.NAVIGATION else BlockedKind.SUBRESOURCE
                    stats.record(category, kind, inPrivateTab = false)
                }
            }
        }
        workers.forEach { it.start() }
        start.countDown()
        workers.forEach { it.join(30_000) }

        // The old @Volatile counter under-reported here, non-deterministically.
        assertEquals(threads * perThread, stats.normal.value.total)
    }

    @Test
    fun concurrentWritesInBothModesStayInTheirOwnBucket() {
        val threads = 8
        val perThread = 250
        val start = CountDownLatch(1)
        val workers = (0 until threads).map { worker ->
            Thread {
                start.await()
                repeat(perThread) {
                    stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = worker % 2 == 0)
                }
            }
        }
        workers.forEach { it.start() }
        start.countDown()
        workers.forEach { it.join(30_000) }

        assertEquals(4 * perThread, stats.normal.value.total)
        assertEquals(4 * perThread, stats.privateBrowsing.value.total)
        assertEquals(threads * perThread, stats.normal.value.total + stats.privateBrowsing.value.total)
    }

    // ---- observability -----------------------------------------------------------------------

    @Test
    fun aCollectorSeesEveryUpdateWithoutPolling() {
        val emitted = mutableListOf<Int>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val job = scope.launch { stats.normal.collect { emitted += it.total } }

        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = false)
        stats.record(BlockCategory.TRACKER, BlockedKind.NAVIGATION, inPrivateTab = false)
        job.cancel()

        assertEquals(listOf(0, 1, 2), emitted)
    }

    @Test
    fun privateUpdatesDoNotWakeANormalCollector() {
        val emitted = mutableListOf<Int>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val job = scope.launch { stats.normal.collect { emitted += it.total } }

        stats.record(BlockCategory.AD, BlockedKind.SUBRESOURCE, inPrivateTab = true)
        job.cancel()

        assertEquals(listOf(0), emitted)
        assertTrue(emitted.size == 1)
    }
}
