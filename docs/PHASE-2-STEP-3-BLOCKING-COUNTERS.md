# Phase 2 · Step 3 — Thread-safe, observable blocking counters

**Scope:** the ad/tracker blocking statistics only. No engine rules, no filter lists, no allowlist UI,
no cosmetic filtering, no Windows code.

**Status:** implemented, built and tested in CI (§7).

---

## 1. Audit of the previous implementation

Every place a counter existed, changed, or was shown, in the merged `main` (`58adeae`):

| Kind | Location | Detail |
| --- | --- | --- |
| Storage | `privacy/RequestBlocker.kt:18` | `@Volatile var adsBlocked: Int = 0` |
| Storage | `privacy/RequestBlocker.kt:20` | `@Volatile var trackersBlocked: Int = 0` |
| Increment | `privacy/RequestBlocker.kt:28-29` | `if (ad) adsBlocked++ else if (tracker) trackersBlocked++` — inside `shouldBlock(...)` |
| Caller of the increment | `MainActivity.kt:154` | `pageCallbacks.shouldBlock = { url -> blocker.shouldBlock(...) }` |
| Execution thread | `WebViewPageFactory.shouldInterceptRequest` | WebView's **background interception threads**, possibly several at once |
| Read / display | `MainActivity.kt:579-580` | `StatTile("Ads", blocker.adsBlocked.toString(), …)`, same for trackers — PRIVACY sheet |
| Reset | — | **none** anywhere |
| Persistence | — | none (the legacy read `@Volatile` values; nothing on disk) |
| Lifetime | `MainActivity.kt:88` | `RequestBlocker()` created in `onCreate` → **rotation reset the counts** |
| Private handling | — | none; a private tab's blocks were added to the same numbers |

## 2. What was wrong with it

1. **Lost updates.** `@Volatile` guarantees visibility, not atomicity. `++` is read-modify-write, so
   two interception threads finishing together can drop one count each. The displayed number was
   therefore non-deterministically low — a statistics bug, and a *privacy* honesty bug, since the app
   claims these counts reflect what it blocked.
2. **Counting welded to matching.** The predicate that decides whether to block also mutated global
   state, so re-evaluating a decision changed a statistic, and any future second caller of the
   predicate would corrupt the numbers.
3. **No classification.** `shouldBlock` cannot see `isForMainFrame`, so a blocked top-level
   navigation and a blocked tracking pixel were added to the same integer. Step 2 made those two
   outcomes genuinely different; the counters did not follow.
4. **Not observable.** Reading a `@Volatile Int` inside a composable registers no snapshot read, so
   the sheet showed a value frozen at the moment it composed.
5. **Statistics crossed the privacy boundary** and survived rotation only by accident of the
   Activity's lifetime.

## 3. The design

### 3.1 Matching becomes pure

`RequestBlocker` keeps **exactly** the same host sets, the same `Uri.parse(url).host` extraction, the
same `lowercase().trimEnd('.')` normalisation, the same single-label rejection, the same allowlist
test (`host == it || host.endsWith(".$it")`) and the same ad-before-tracker precedence. Two changes
only:

```kotlin
fun classify(url, adsEnabled, trackersEnabled, allowlistedHost = null): BlockCategory  // was shouldBlock(): Boolean
internal fun classifyHost(host, …): BlockCategory                                     // extracted, pure, testable
```

`BlockCategory` is `NONE | AD | TRACKER`. Nothing in the matcher mutates anything, so calling it once
or a thousand times cannot change a statistic.

### 3.2 Counting moves to the served outcome

The single interception point already knows both facts the counters need — `request.isForMainFrame`
and the tab's privacy mode — so counting happens there, driven by the outcome:

```kotlin
countingKindFor(outcome)   // Allow → null | BlockSubresource → SUBRESOURCE | BlockMainFrame → NAVIGATION
```

and exactly one call site:

```kotlin
countingKindFor(outcome)?.let { kind -> callbacks.onBlockedRequest(category, kind, private) }
```

Consequences, all structural rather than conventional:

* an allowed request returns `null` and can never be counted;
* one interception produces at most one record, because there is one call site;
* page lifecycle callbacks (`onPageStarted`, `onPageFinished`, `doUpdateVisitedHistory`,
  `onProgress`) never touch statistics, so finishing, reloading the UI, or walking history cannot
  inflate the numbers;
* the matcher is called once per request and its result is reused for both the decision and the
  classification, so a request cannot be classified as two things.

**Deliberately not deduped:** two blocked requests for the same URL from the same page (two ad
frames from one host) are two real blocked requests, and a reload is a second set of them. Deduping
by URL would *under*-count. WebView reports one `shouldInterceptRequest` per request, and the
counting rule above is the only place a number can move.

### 3.3 Thread-safe and observable in one mechanism

```kotlin
private val normalCounts  = MutableStateFlow(BlockingCounts.EMPTY)
private val privateCounts = MutableStateFlow(BlockingCounts.EMPTY)

target.update { snapshot -> snapshot.plus(category, kind) }   // compare-and-set loop
```

`BlockingCounts` is an **immutable** snapshot with four cells (ad × subresource, ad × navigation,
tracker × subresource, tracker × navigation) and derived totals (`ads`, `trackers`, `subresources`,
`navigations`, `total`). `MutableStateFlow.update` retries on contention instead of losing a write,
so N concurrent interception threads produce exactly N increments. The same `StateFlow` is what
Compose collects (`collectAsState`), so the privacy sheet recomposes by itself — the mechanism that
makes the counters safe is the mechanism that makes them live.

### 3.4 Lifetime

A small `BlockingStatsViewModel` holds the instance: it survives configuration changes (rotating the
phone no longer erases the session counts) and dies with the process. It deliberately does **not**
use `SavedStateHandle` — the counts are never written to a bundle, a file, or a database. "This
session" means this process.

### 3.5 Private statistics — chosen behaviour

* Private-tab blocks go into a **separate bucket** and are never added to the normal one.
* A private tab's privacy sheet shows *only* that bucket, labelled "Blocked this session · private".
* The private bucket is zeroed the instant private browsing ends — in the existing
  `applyModeChangeIfNeeded` path that already destroys the private WebView pool and clears cookies —
  so nothing survives the mode it belongs to.
* Neither bucket is persisted, so a private session leaves no trace on disk.

The result: normal statistics can never include private activity, and private statistics cannot be
read once private mode has ended. This is a statistics property; it does **not** make cookies or
WebView storage private, and nothing here claims it does.

### 3.6 Reset

`resetSession()` zeroes both buckets. It is reachable as "Reset session counts" in the privacy sheet
and is also applied by the existing "Clear browsing data" action. Reset is the only way a normal
count decreases.

## 4. Files

| File | Change |
| --- | --- |
| `privacy/BlockingCounts.kt` | **new** — `BlockCategory`, `BlockedKind`, immutable `BlockingCounts`, pure `countingKindFor` |
| `privacy/BlockingStats.kt` | **new** — two `StateFlow` buckets, CAS increments, `resetSession`, `clearPrivate`, `forMode` |
| `privacy/BlockingStatsViewModel.kt` | **new** — screen-lifetime holder (survives rotation, never persisted) |
| `privacy/RequestBlocker.kt` | counters removed; `shouldBlock` → `classify` + pure `classifyHost`; rules unchanged |
| `ui/browser/WebViewPageFactory.kt` | `shouldBlock` callback → `classify(url, privateTab)` + `onBlockedRequest(category, kind, privateTab)`; one record per blocked outcome |
| `MainActivity.kt` | stats from the ViewModel; sheet reads `collectAsState`; private bucket cleared on leaving private mode; reset action |
| `app/proguard-rules.pro` | keep the ViewModel's no-arg constructor for minified release builds |
| `privacy/RequestInterception.kt`, `BlockedPage.kt`, `HistoryPolicy.kt` | **untouched** (Step 2 behaviour preserved) |

## 5. Behaviour

| Situation | Before | Now |
| --- | --- | --- |
| Several subresources blocked at once | `++` races, count can be low | every increment lands (CAS loop) |
| Blocked top-level navigation | added to the same "Ads"/"Trackers" number | counted as a navigation, reported separately ("page loads stopped") |
| Allowed request | not counted, but only because the matcher happened not to fire | structurally uncountable |
| Re-reading a blocking decision | could increment | cannot (matcher is pure) |
| Page finished / history event | — | cannot change a statistic |
| Privacy sheet open while requests are blocked | stale number until something else recomposed | live |
| Rotate the phone | counts reset | counts survive |
| Private tab blocks something | mixed into normal numbers | private bucket only, shown only in private mode, cleared when private mode ends |
| Reset | impossible | "Reset session counts" / "Clear browsing data" |

## 6. Tests

32 new pure-JVM tests (97 → 129 total):

* `BlockingStatsTest` (18) — empty start; one cell per increment; navigation counted apart from
  subresources; ads/trackers separate; `NONE` counts nothing; the counting rule (`Allow` → nothing,
  subresource → subresource, main frame → navigation); private never touches normal and vice versa;
  `clearPrivate` keeps normal; `resetSession` zeroes both and keeps working; `forMode` returns the
  right bucket; snapshots stay immutable; **8 threads × 500 concurrent increments lose none**; two
  modes under concurrent load stay separate and add up; a collector sees every update in order and
  private updates do not wake a normal collector.
* `RequestBlockerClassificationTest` (14) — ad host and subdomain; tracker host and subdomain;
  unrelated and lookalike hosts (`notdoubleclick.net`, `doubleclick.net.example.com`,
  `evil-google-analytics.com`) are not matched; single-label and null hosts are not matched; each
  switch off independently and both off; allowlist covers host and subdomains, does not unblock
  others, and matches only on a dot boundary.

`shouldInterceptRequest` and `Uri` host extraction remain Android-only; the parts that can drift
(matching, classification, counting) are pure and covered.

## 7. Verification

Branch `arena/c580c685-luminous`. The first push (`6d958ae`) **failed** to compile:

| Run | Workflow | Result |
| --- | --- | --- |
| `46479213517` | Android CI | **failure** — `:app:compileDebugKotlin` / `:app:compileReleaseKotlin`: `RequestBlocker.kt:35 'public' function exposes its 'internal' return type 'BlockCategory'` |

Fixed in `b03176c` by making `RequestBlocker` module-internal (it has no consumer outside the app
module). Re-run, all green:

| Workflow | Run | Result |
| --- | --- | --- |
| Android CI (push) | `46479990201` | **success** — `Build and run unit tests` green, 129 tests |
| Android CI (pull_request, PR #8) | `46480003024` | **success** |
| Publish latest installable debug APK | `46479990235` | **success** — `Luminous-debug.apk` 19,642,844 B |

The only check annotation on the green run is a pre-existing GitHub Actions notice ("Node.js 20 is
deprecated" for `gradle/actions/setup-gradle@v4`), unrelated to this change.

APK size grew by ~16 KB (19,626,464 → 19,642,844 B): the new Kotlin classes. No dependency added.

CI has no emulator, so the live-updating sheet, the rotation behaviour and the private bucket's
clearing are checked on a device (§8). The counting rule, classification, reset and concurrency are
covered by the 32 new unit tests.

## 8. On-device check

1. Open a content-heavy site: the privacy sheet's numbers should rise while the page loads, without
   touching anything.
2. Leave the sheet open while a page loads in the background tab: the tiles should tick up live.
3. Rotate the phone with a non-zero count: the number must not reset.
4. Open a private tab, visit a site with ads, open the privacy sheet: it must say "Blocked this
   session · private" and show only private counts. Close private mode: the normal tab's numbers must
   be unchanged, and re-entering private mode must show 0.
5. "Reset session counts" → both tiles return to 0. Blocking continues to work afterwards.

## 9. Deliberately not in this step

Filter-list downloads, per-site allowlist UI, cosmetic filtering (Phase 3); the engine's host sets;
Step 2 block page and history policy; tab retention; Windows. No new dependency was added.
