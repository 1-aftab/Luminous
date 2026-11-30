# Phase 2 · Step 2 — Main-frame navigation safety

**Scope:** make ad/tracker blocking behave correctly for *top-level navigations*, without touching
the blocking engine, the counters, the privacy screens, or any Windows code.

**Status:** implemented, built and tested in CI (see §7).

---

## 1. The defect

`WebViewPageFactory.shouldInterceptRequest` answered **every** blocked request the same way:

```kotlin
if (callbacks.shouldBlock(request.url.toString())) {
    return WebResourceResponse("text/plain", "utf-8", 204, "Blocked", emptyMap(), <empty>)
}
```

For a blocked `<img>` or script that is correct — nothing is drawn and nothing loads. For a blocked
*top-level navigation* it is not: the returned response **is the document**. A 204 with an empty
body therefore replaced the page the user asked for with a blank, scriptless, untitled document.
The address bar showed the destination, the screen showed nothing, and there was no indication that
anything had been blocked or why.

It was also inconsistent: a blocked navigation and a blocked pixel were indistinguishable in code,
in history, and to the user.

## 2. What WebView actually allows

Checked against the `WebResourceRequest`/`WebResourceResponse` contracts before designing:

| Fact | Consequence for this step |
| --- | --- |
| `shouldInterceptRequest` is called **only for GET** requests | A POST navigation cannot be answered synthetically, so it is always allowed — never fake-blocked. |
| It is called for the main frame **and** for every subresource | One entry point must branch on `request.isForMainFrame`. |
| It is called for **each redirect hop**, with `isForMainFrame = true` | A 302 into a tracker domain is caught exactly like a direct visit — no extra machinery, no loop. |
| The returned response **is** the document | The only way to show anything is to return real HTML. |
| The returned response's headers are point-in-time | No cookies, no caching: `Cache-Control: no-store` and a `Content-Security-Policy` can ride along. |
| WebView records URL and history itself, regardless of our body | Back/forward keep working; the address bar shows what was attempted; the block page can also be kept out of *our* history. |
| `blob:`, `data:`, WebSocket and JS-initiated loads are never intercepted | Not this step's problem; blocking stays where it already is. |
| `shouldOverrideUrlLoading` is **not** called for redirects or POST | `shouldInterceptRequest` remains the single enforcement point. |

## 3. Design

Three outcomes, decided by one pure function:

```kotlin
sealed interface InterceptOutcome {
    data object Allow : InterceptOutcome                        // let WebView do it
    data object BlockSubresource : InterceptOutcome             // 204, invisible (unchanged)
    data class BlockMainFrame(val url: String, val host: String) : InterceptOutcome  // real page
}
```

`RequestInterceptionPolicy.decide(url, isForMainFrame, method, shouldBlock)` orders its checks so
that the unsafe answers are impossible by construction:

1. blank/absent URL → **Allow** (nothing to judge, nothing to break);
2. anything that is not `GET` → **Allow** (never fabricate a POST response);
3. not blocked by the engine → **Allow**;
4. blocked + main frame → **BlockMainFrame**;
5. blocked + anything else → **BlockSubresource**.

The engine predicate is called with the URL exactly as WebView sent it (no normalisation), so
blocking decisions are byte-for-byte what they were in Step 1.

### The block page

`privacy/BlockedPage.kt` builds a single self-contained document:

* **no scripts** — nothing to execute;
* **no subresources** — no image, font, stylesheet or `<link>`, so displaying the block page cannot
  contact the origin that was just blocked, or anyone else;
* **no navigation** — no link, form, or meta refresh, so there is no redirect and therefore no loop;
* inline CSS only, `Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'`,
  `X-Content-Type-Options: nosniff`, `Cache-Control: no-store`;
* the requested host is HTML-escaped and truncated to 120 characters before display; markup in a
  URL can never become markup in the page;
* it looks like Luminous (INK/PANEL/LINE/AMBER from the Phase 1 palette) and says plainly what
  happened: decided locally, nothing was requested from that site, use Back or the shield menu.

Its `<title>` — "Blocked by Luminous" — is what the tab strip and the address bar show.

### History

Because WebView reports the blocked URL as the finished page, history would otherwise record a visit
to a domain that was never loaded. Each page handle keeps a small `AtomicReference` of the document
it substituted; `onPageFinished` reports `wasBlockedPage` when it matches, and
`HistoryPolicy.shouldRecord(url, privateTab, wasBlockedPage)` refuses it. The same policy replaces
the old `url.startsWith("http")` check, which would also have accepted `httpfoo`.

Tab retention from Step 1 is untouched: one WebView per tab, the same instance reused, and the block
page is simply an ordinary document inside that WebView.

## 4. Files

| File | Change |
| --- | --- |
| `privacy/RequestInterception.kt` | **new** — `InterceptOutcome`, `RequestInterceptionPolicy.decide`, display-only `hostOf` |
| `privacy/BlockedPage.kt` | **new** — inert block-page HTML + escaping/truncation |
| `privacy/HistoryPolicy.kt` | **new** — what may enter local history |
| `ui/browser/WebViewPageFactory.kt` | interception branches on `isForMainFrame`; `PageFinishedInfo` carries `wasBlockedPage`; `AtomicReference` marker |
| `MainActivity.kt` | `onPageFinished` consumes `PageFinishedInfo` and gates history with `HistoryPolicy` |
| `privacy/RequestBlocker.kt` | **unchanged** — engine and counters are Step 3 |

## 5. Behaviour

| Situation | Before | Now |
| --- | --- | --- |
| Top-level navigation to a blocked domain | blank page, no explanation | block page: what was blocked, why, how to go back |
| Redirect (302) into a blocked domain | blank page after the hop | block page, destination never loaded, no loop |
| Blocked subresource (image, script, XHR) | 204, invisible | 204, invisible (byte-for-byte unchanged) |
| POST to a blocked domain | `shouldInterceptRequest` not called; request proceeded | unchanged (explicitly allowed) |
| Normal navigation, redirects, downloads, external `intent:`/`mailto:` URIs | worked | unchanged |
| TLS error, Safe Browsing | rejected / left to WebView | unchanged |
| Blocked page in history | ad domain recorded as visited | not recorded |
| Private tab | not recorded | not recorded |

## 6. Tests

31 new unit tests (66 → 97 total), all pure JVM:

* `RequestInterceptionPolicyTest` (16) — blocked main frame is a *navigation* outcome and never a
  subresource one; redirect hop into a tracker; allowed main frame and subresource; POST and absent
  method are allowed; blank/null/malformed URLs are allowed; engine sees the URL unchanged; subdomain
  and IPv6 host extraction; junk hosts yield `""` rather than a guess.
* `BlockedPageTest` (10) — no `<script>`, no `javascript:`, no `on*=` handlers; no `<img>`, `<link>`,
  `<iframe>`, `src=`, `href=`, `@import` or `url(`; no `://` at all when the host is known; CSP is
  declared; the title is what the tab shows; hostile URL text is escaped; long targets truncated.
* `HistoryPolicyTest` (5) — blocked, private, blocked-in-private and non-web documents are refused.

`shouldInterceptRequest` itself still cannot be unit tested (it needs a live WebView), which is why
the decision was extracted; the WebView-side wiring is verified on a device (§8).

## 7. Verification

Source commit `8684b8f`, branch `arena/91fe3580-luminous`, GitHub Actions — all green:

| Workflow | Run | Result |
| --- | --- | --- |
| Android CI — *Compile and test (no artifact upload)* (push event) | `46475911969` | **success** — `Build and run unit tests` green (97 tests), no check annotations |
| Android CI — *Compile and test (no artifact upload)* (pull-request event, PR #7) | `46475898442` | **success** — same job green |
| Publish latest installable debug APK | `46475898332` | **success** — unit tests + debug APK, `Verify APK and create checksum`, rolling release refreshed |

`debug-latest` asset: `Luminous-debug.apk`, 19,626,464 bytes (≈18.7 MiB) — the same size as Step 1,
confirming no new dependency and no added bulk.

CI has no emulator, so the block page rendering and the WebView wiring are checked on a device (§8);
the decision the WebView consults is covered by the 16 policy tests.

## 8. On-device check

1. Open a domain you know is on the built-in list (an ad/redirect host) in a normal tab.
2. Expect the Luminous block page — not a blank screen — with the host named, and Back still working.
3. Open History: the blocked host must not be listed.
4. Visit an ordinary site: ads stay invisible (no layout holes), pages behave as before.
5. Follow a legitimate link that redirects through a tracker: expect the block page, with no loop and
   no automatic retry.

## 9. Deliberately not in this step

Counters and their thread safety (Step 3), per-site allowlist and the shield toggles' persistence
(Phase 3), cosmetic filtering (Phase 3), filter-list downloads (Phase 3), renderer-crash recovery,
cookie isolation. No engine change, no statistics change, no Windows code.
