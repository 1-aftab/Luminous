package com.luminous.browser.privacy

/**
 * What the browser should do with one intercepted request.
 *
 * The distinction that matters: a blocked *subresource* is invisible, so an empty response is the
 * right answer; a blocked *top-level navigation* is the document the user is looking at, so an
 * empty response produces a blank page. Those two cases were previously collapsed into one, which
 * is the defect this file exists to prevent from coming back.
 */
internal sealed interface InterceptOutcome {

    /** Not blocked. Let WebView perform the request normally. */
    data object Allow : InterceptOutcome

    /** Blocked subresource: respond with an empty body and no visible surface. */
    data object BlockSubresource : InterceptOutcome

    /** Blocked top-level navigation: a real page must be shown, never a blank document. */
    data class BlockMainFrame(val url: String, val host: String) : InterceptOutcome
}

/**
 * Decides how to answer an intercepted request.
 *
 * Pure and stateless on purpose: `shouldInterceptRequest` runs on WebView's background threads and
 * cannot be unit tested, so the decision lives here where it can.
 *
 * WebView facts this encodes:
 *  - `shouldInterceptRequest` is only called for `GET`. A `POST` navigation cannot be answered with
 *    a synthetic response, so it is always allowed rather than pretended to be blocked.
 *  - redirect hops arrive as main-frame requests, so a redirect into a blocked domain is handled
 *    exactly like a direct navigation to it.
 *  - anything we cannot understand is allowed. Blocking unfamiliar requests breaks the web.
 */
internal object RequestInterceptionPolicy {

    fun decide(
        url: String?,
        isForMainFrame: Boolean,
        method: String?,
        shouldBlock: (String) -> Boolean
    ): InterceptOutcome {
        val target = url?.trim().orEmpty()
        if (target.isEmpty()) return InterceptOutcome.Allow

        // WebView only intercepts GET. Guard anyway: answering a POST with a fabricated document
        // would look like a successful submission that silently went nowhere.
        val isGet = method == null || method.equals("GET", ignoreCase = true)
        if (!isGet) return InterceptOutcome.Allow

        if (!shouldBlock(target)) return InterceptOutcome.Allow

        return if (isForMainFrame) {
            InterceptOutcome.BlockMainFrame(url = target, host = hostOf(target))
        } else {
            InterceptOutcome.BlockSubresource
        }
    }
}

/** A leading `scheme:` with no dots, so `example.com:8080` is not mistaken for a scheme. */
private val SCHEME_WITHOUT_AUTHORITY = Regex("^[a-zA-Z][a-zA-Z0-9+\\-]*:")

/**
 * Best-effort host extraction for *display* only.
 *
 * The blocking decision always comes from the engine's own URL parsing; this never decides whether
 * to block, so a surprise here can only affect a label.
 */
internal fun hostOf(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return ""

    val afterScheme = when {
        trimmed.contains("://") -> trimmed.substringAfter("://")
        SCHEME_WITHOUT_AUTHORITY.containsMatchIn(trimmed) -> return "" // about:blank, mailto:…
        else -> trimmed
    }

    val withoutCredentials = afterScheme.substringAfterLast('@')
    val authority = withoutCredentials.takeWhile { it != '/' && it != '?' && it != '#' }
    if (authority.isEmpty()) return ""

    // IPv6 literals keep their brackets; everything after the closing bracket is port.
    if (authority.startsWith("[")) {
        val close = authority.indexOf(']')
        return if (close > 0) authority.substring(0, close + 1).lowercase() else authority.lowercase()
    }

    val host = if (authority.count { it == ':' } == 1) authority.substringBefore(':') else authority
    return host.trimEnd('.').lowercase()
}
