# Phase 2, Step 1 — Tab retention

**Goal:** switching tabs preserves each tab's WebView, loaded page, scroll position and
back/forward history. Nothing else in this step: no engine, no new screens, no main-frame change,
no counter change.

---

## 1. Audit — why switching tabs destroyed the page

All five causes were present in the code inherited from Phase 1:

| # | Cause | Location (before) |
|---|---|---|
| 1 | `key(activeTab.id) { BrowserWebView(...) }` gave every tab a **different composition identity**, so selecting another tab tore the subtree down. | `MainActivity.kt:234` |
| 2 | Inside, `AndroidView(factory = { WebView(ctx) ... }, onRelease = { it.destroy() })` ran `destroy()` on teardown — page, scroll and back/forward list gone. | `MainActivity.kt:468` |
| 3 | The tab click handler also set `webView = null`, discarding the toolbar's handle before recomposition. | `MainActivity.kt:293` |
| 4 | `data class BrowserTab(var url, var title, ...)` inside a `SnapshotStateList`: field mutation does not notify Compose, so surviving tab data was unreliable (audit A1). | `MainActivity.kt:81` |
| 5 | Tabs lived in `remember` only — process death lost every tab (audit A3). | `MainActivity.kt:107` |

The old behaviour was therefore: *one live page at a time, rebuilt from a URL string on every
switch.*

## 2. Architecture

```
BrowserViewModel (SavedStateHandle)
  └── TabState(tabs: List<BrowserTab>, activeId)     immutable; every op returns new state
        BrowserTab: val id, url, title, privateTab, isLoading, loaded, canGoBack, canGoForward
        TabStateCodec                                  private tabs never serialised

TabWebViewStore (pure Kotlin)                        bounded LRU, keyed by tab id
  pools: HashMap<Boolean /*private*/, LinkedHashMap<Long, PageHandle>(accessOrder = true)>
  obtain(tab)  → same instance if resident, else create; evict LRU beyond cap
  release / releasePool / releaseAll → destroyPage() exactly once
  cap: 3 pages on phones (smallest width < 600 dp), 5 on tablets

PageHandle (interface, Android-free)   pausePage / resumePage / destroyPage
  └── WebViewPageHandle (Android)      holds the WebView, navigateTo(), applyDesktopMode()

TabWebViewHost (Compose)
  ONE stable FrameLayout, NOT keyed by tab id
  update   → detach previous (pause) + attach current (resume)
  onRelease→ detach + pause, never destroy
  lifecycle→ ON_STOP pauses the attached page, ON_START resumes it
```

Why this shape:

- **Ownership outside composition.** Compose can appear and disappear for a tab (start page,
  overlay, configuration change) without that meaning the page is finished. The store, not
  composition, decides lifetime.
- **Immutable state.** Compose observes a single `TabState`; tab data cannot be silently mutated,
  and the reducer is testable without a device.
- **ViewModels for the tab list, not for WebViews.** The tab list may outlive the Activity
  (configuration change, process death). A WebView may not — it must be destroyed with the
  Activity. Keeping them in separate owners is what makes both safe.

### Selection path (the important one)

```
tab clicked
  → applyModeChangeIfNeeded(...)         (only when crossing the private boundary)
  → viewModel.activate(id)               TabState published
  → recomposition: TabWebViewHost gets a new tab
  → remember(tab.id) → store.obtain(tab) → existing handle (MRU promoted)
  → AndroidView.update: previous.pausePage(); removeView; addView(new); resumePage()
```

No `loadUrl`, no `destroy`, no reload. The WebView was never told anything happened.

## 3. Lifecycle and privacy rules

| Situation | Behaviour |
|---|---|
| Switch to a tab still resident | Same WebView instance attached; page, scroll and history untouched |
| Switch to an evicted tab (`loaded == false`) | New WebView, reloads from the saved URL; the tab switcher says "reloads when opened" |
| Cap exceeded | Least recently used page destroyed; the tab being opened is always the most recent, so it can never be its own victim |
| Tab closed | `store.release(id, private)` destroys it, then the tab is removed from state |
| Start page shown (Home) | Page detached and paused, kept resident; returning re-attaches it |
| Activity stopped | Attached page paused; already-detached pages are paused already |
| Activity destroyed | `DisposableEffect` → `store.releaseAll()`; every WebView is destroyed |
| Configuration change, process death | Tab list restored from `SavedStateHandle` with `loaded = false`; pages reload on demand |
| Private ↔ normal | **The pool being left is destroyed**, so a private page can never be reattached afterwards; the shared cookie jar and WebStorage are cleared exactly as before |

**Honest limitation, unchanged by this step:** WebView's cookie jar is process-global. Clearing it
at the private boundary is not cookie isolation, and neither the UI nor the README claims it is.
`ProfileStore` isolation remains the Phase 4 decision.

## 4. Files

| File | Change |
|---|---|
| `ui/tabs/BrowserTab.kt` | **new** — immutable `BrowserTab`, `TabState` reducer, `SavedTabs` + `TabStateCodec` |
| `ui/tabs/BrowserViewModel.kt` | **new** — tab list in `mutableStateOf`, `SavedStateHandle` persistence |
| `ui/browser/TabWebViewStore.kt` | **new** — `PageHandle` interface + bounded LRU store |
| `ui/browser/WebViewPageFactory.kt` | **new** — WebView construction moved out of composition (settings, TLS, Safe Browsing, downloads, permission denial preserved), `WebViewPageHandle` |
| `ui/browser/TabWebViewHost.kt` | **new** — stable container, attach/detach, lifecycle pause/resume |
| `MainActivity.kt` | tab state moved to the ViewModel; `key(...)` + `BrowserWebView` removed; toolbar reads `activeTab.canGoBack/canGoForward`; mode-boundary handling centralised in `applyModeChangeIfNeeded` |
| `app/proguard-rules.pro` | keep rule for the ViewModel's `SavedStateHandle` constructor (R8 would otherwise strip it in minified release builds) |
| `test/.../tabs/TabStateTest.kt` | **new** — 16 tests |
| `test/.../tabs/TabStateCodecTest.kt` | **new** — 9 tests |
| `test/.../tabs/TabWebViewStoreTest.kt` | **new** — 15 tests |

Behaviour fixed along the way (small, deliberate, documented):

- A private tab created with a URL now loads it. The old factory had `if (!privateMode) loadUrl(url)`.
- History entries are added only on a committed page load, not on every `doUpdateVisitedHistory`
  callback (that callback now updates back/forward affordances without touching Room).
- Desktop-mode changes no longer rebuild the WebView; the UA is applied to the resident page.

## 5. Test plan

40 new JVM test methods, no device and no Robolectric:

- **TabStateTest** — add/activate/replace/close semantics; closing the active tab activates its left
  neighbour; closing the last tab yields one fresh non-private tab; switching A→B→A preserves both
  tabs' URL, title, privacy flag and history flags; resident sets drive `loaded`.
- **TabStateCodecTest** — private tabs and their URLs are never persisted; round trip preserves
  order, URLs, titles and the active tab; corrupt/mismatched saved data degrades to a fresh tab
  instead of crashing; restored tabs are never `loaded` and never private.
- **TabWebViewStoreTest** — `obtain` twice returns the *same* handle (this is the "no reload" proof);
  switching away and back keeps the instance with `destroyCount == 0`; over-cap evicts the LRU;
  a recently used tab survives eviction; the tab being opened is never its own victim; eviction and
  release destroy exactly once; private and normal pools are independent; leaving private mode
  destroys only private pages; `releaseAll` destroys both pools and is idempotent; pause/resume are
  forwarded; cap is 3 on phones and 5 from 600 dp.

What these tests cannot prove, and I will not claim: that a real WebView shows the same scroll
offset after re-attach, or that a specific page keeps painting state. That needs a device or an
instrumented test. The unit tests prove the browser never destroys or recreates a resident page —
which is the actual defect being fixed.

## 6. Acceptance criteria

| # | Criterion | How verified |
|---|---|---|
| B1 | Debug and release builds compile; all unit tests pass | GitHub Actions run IDs recorded below |
| B2 | Switching tabs does not reload a resident tab | `TabWebViewStoreTest.obtain…ReturnsTheSamePage`, `switchingAwayAndBack…` |
| B3 | Back/forward history is preserved across switches | Same identity guarantees + `canGoBack/canGoForward` held per tab (`TabStateTest.historyFlagsAreIndependentPerTab`) |
| B4 | Closing a tab destroys its page exactly once | `releasingATabDestroysAndForgetsIt` |
| B5 | LRU cap holds and never evicts the active tab | `exceedingTheCapEvictsTheLeastRecentlyUsed`, `theTabBeingOpenedIsNeverItsOwnVictim` |
| B6 | Private pages cannot survive leaving private mode | `leavingPrivateModeDestroysOnlyPrivatePages`, `privateTabsAreNeverPersisted` |
| B7 | Tabs survive process death, private tabs do not | `TabStateCodecTest` (9 tests) |
| B8 | No existing feature removed | feature inventory from the audit is untouched; all listeners (TLS cancel, Safe Browsing, permission deny, downloads, external URI, find, share, copy, desktop UA, data clearing, consent, tour) are present in `WebViewPageFactory`/`MainActivity` |

## 7. Verification record

| Run | Workflow | Outcome |
|---|---|---|
| [46472051434](https://github.com/1-aftab/Luminous/actions/runs/46472051434) | Android CI | **success** — 66 unit tests, debug APK, minified release APK (R8 with the new keep rule) |
| [46472052834](https://github.com/1-aftab/Luminous/actions/runs/46472052834) | Publish latest installable debug APK | **success** — APK built, `unzip`-verified, rolling release refreshed (19.6 MB) |

Both runs passed on the first attempt with no build fixes required.

### Device check you can do in two minutes

The unit tests prove the browser never destroys or rebuilds a resident page. Whether a *real* WebView
keeps its scroll offset is only observable on hardware:

1. Install the rolling debug APK from `releases/tag/debug-latest` (uninstall the previous debug build
   first if Android rejects the update).
2. Open three tabs, e.g. a long article, a second site, and a third.
3. Scroll halfway down tab 1, switch to tab 2, then back to tab 1.
4. Expected: the page is still there, still scrolled, and **Back** is enabled and returns to the
   previous page in that tab.
5. Tap **Home** on that tab, then open a different site; **Back** should return to the article, because
   the page was retained rather than destroyed.
6. Open 4+ tabs on a phone and revisit the oldest: the tab switcher says "reloads when opened" — that
   is the LRU working, not a bug.

## 8. Not in this step

Main-frame interception safety (Step 2), thread-safe observable counters (Step 3), redesigned
screens, `:core` extraction, Room v2, filter engine, Windows. Renderer-kill recovery
(`onRenderProcessGone`) is also untouched — a killed renderer still blanks the page.
