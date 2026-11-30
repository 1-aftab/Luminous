package com.luminous.browser.privacy

/**
 * Decides whether a finished page belongs in local browsing history.
 *
 * Three conditions, each with a reason:
 *  - private tabs are never recorded;
 *  - a page Luminous itself served because it blocked the navigation is not a page the user
 *    visited, so an ad domain does not pollute history;
 *  - only real web documents are recorded. The previous check was `url.startsWith("http")`, which
 *    would also have accepted `httpfoo`.
 */
internal object HistoryPolicy {

    fun shouldRecord(url: String, privateTab: Boolean, wasBlockedPage: Boolean): Boolean {
        if (privateTab || wasBlockedPage) return false
        return url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
    }
}
