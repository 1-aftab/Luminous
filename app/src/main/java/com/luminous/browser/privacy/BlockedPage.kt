package com.luminous.browser.privacy

/**
 * The page shown in place of a blocked top-level navigation.
 *
 * Constraints, all deliberate:
 *  - **No scripts.** Nothing to execute, nothing to weaken.
 *  - **No subresources.** No image, font, stylesheet or icon is fetched, so showing the block page
 *    cannot itself contact the blocked origin or any third party.
 *  - **No navigation.** No link, meta refresh or form, so there is no redirect and no loop.
 *  - **Escaped and truncated** input: the requested URL is untrusted text and is never inserted
 *    into the document as markup.
 *
 * Everything is inline, so the page renders identically with the network unavailable.
 */
internal object BlockedPage {

    const val TITLE = "Blocked by Luminous"

    private const val MAX_DISPLAY_LENGTH = 120

    fun html(url: String, host: String, blackTheme: Boolean = false): String {
        val shown = displayTarget(url, host)
        val label = "Blocked address"
        val background = if (blackTheme) "#000000" else "#FFFFFF"
        val surface = if (blackTheme) "#111111" else "#F7F7F7"
        val border = if (blackTheme) "#343434" else "#D6D6D6"
        val text = if (blackTheme) "#F5F5F5" else "#111111"
        val muted = if (blackTheme) "#ADADAD" else "#686868"
        val quiet = if (blackTheme) "#888888" else "#777777"
        return """<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
<title>$TITLE</title>
<style>
:root{color-scheme:${if (blackTheme) "dark" else "light"}}
*{box-sizing:border-box}
body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:$background;color:$text;font:14px/1.55 -apple-system,Roboto,system-ui,sans-serif;padding:24px}
main{width:100%;max-width:430px}
.brand{display:flex;align-items:center;gap:10px;margin-bottom:30px}
.mark{width:30px;height:30px;border:1px solid $border;border-radius:8px;display:flex;align-items:center;justify-content:center;color:$text;font-size:16px;font-weight:600}
.name{font-size:11px;font-weight:600;letter-spacing:2.1px}
.eyebrow{color:$muted;font-size:10px;font-weight:600;letter-spacing:2px;text-transform:uppercase}
h1{margin:12px 0 14px;font-size:26px;font-weight:400;line-height:1.25}
p{margin:0 0 14px;color:$muted}
.target{margin:18px 0;padding:12px 14px;border:1px solid $border;border-radius:12px;background:$surface;word-break:break-all;font-size:12px;color:$text}
.target span{display:block;margin-bottom:6px;color:$muted;font-size:10px;letter-spacing:1.4px;text-transform:uppercase}
.foot{margin-top:26px;font-size:11px;color:$quiet}
</style></head><body><main>
<div class="brand"><div class="mark">L</div><div class="name">LUMINOUS</div></div>
<div class="eyebrow">Protection active</div>
<h1>This page was blocked.</h1>
<p>The address below matches a domain on Luminous's built-in ad and tracker list. The request was stopped on this device before any content was downloaded.</p>
<div class="target"><span>$label</span>${escape(shown)}</div>
<p>Nothing was requested from that site. Use Back to return to the previous page, or turn off ad or tracker blocking from the shield menu if you trust it.</p>
<p class="foot">Decided locally by Luminous. No browsing data was sent anywhere.</p>
</main></body></html>"""
    }

    internal fun displayTarget(url: String, host: String): String {
        val raw = host.ifBlank { url }
        return if (raw.length <= MAX_DISPLAY_LENGTH) raw else raw.take(MAX_DISPLAY_LENGTH) + "…"
    }

    internal fun escape(text: String): String = buildString(text.length + 16) {
        text.forEach { character ->
            when (character) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(character)
            }
        }
    }
}
