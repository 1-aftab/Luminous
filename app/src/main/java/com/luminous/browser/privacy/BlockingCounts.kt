package com.luminous.browser.privacy

/** What matched, for one request. [NONE] means the request was left alone. */
internal enum class BlockCategory { NONE, AD, TRACKER }

/** What kind of request was blocked — the two cases behave completely differently for the user. */
internal enum class BlockedKind { SUBRESOURCE, NAVIGATION }

/**
 * An immutable snapshot of what Luminous blocked in one privacy mode.
 *
 * Split on both axes on purpose: an ad image and a blocked top-level navigation are the same
 * "blocked request" to a matcher but very different events to a person, so they are counted apart
 * and summarised with derived totals. Immutability is what makes concurrent updates safe — a
 * snapshot is replaced wholesale, never mutated in place.
 */
internal data class BlockingCounts(
    val adSubresources: Int = 0,
    val adNavigations: Int = 0,
    val trackerSubresources: Int = 0,
    val trackerNavigations: Int = 0
) {
    val ads: Int get() = adSubresources + adNavigations
    val trackers: Int get() = trackerSubresources + trackerNavigations
    val subresources: Int get() = adSubresources + trackerSubresources
    val navigations: Int get() = adNavigations + trackerNavigations
    val total: Int get() = ads + trackers

    /** The next snapshot after one more blocked request. Never mutates `this`. */
    fun plus(category: BlockCategory, kind: BlockedKind): BlockingCounts = when {
        category == BlockCategory.AD && kind == BlockedKind.SUBRESOURCE -> copy(adSubresources = adSubresources + 1)
        category == BlockCategory.AD -> copy(adNavigations = adNavigations + 1)
        category == BlockCategory.TRACKER && kind == BlockedKind.SUBRESOURCE -> copy(trackerSubresources = trackerSubresources + 1)
        category == BlockCategory.TRACKER -> copy(trackerNavigations = trackerNavigations + 1)
        else -> this // BlockCategory.NONE is not a block; nothing to count.
    }

    companion object {
        val EMPTY = BlockingCounts()
    }
}

/**
 * The counting rule, kept separate from both the matcher and the WebView so it can be unit tested.
 *
 * Only real blocks count, and they are classified by what they interrupted. An allowed request
 * returns `null` — there is no code path by which "allowed" can increment anything.
 */
internal fun countingKindFor(outcome: InterceptOutcome): BlockedKind? = when (outcome) {
    is InterceptOutcome.Allow -> null
    is InterceptOutcome.BlockSubresource -> BlockedKind.SUBRESOURCE
    is InterceptOutcome.BlockMainFrame -> BlockedKind.NAVIGATION
}
