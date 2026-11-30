# Luminous — Phase 0 Repository Audit

**Date:** 2026-11-30
**Branch:** `arena/6c3f1a31-luminous` (branched from `main` @ `6796dbd`)
**Scope:** read-only audit. No application code was modified to produce this document.

Confidence markers used below:

- **VERIFIED** — checked directly in this repository or through the GitHub API during the audit.
- **EXPECTED** — standard platform/library behaviour, needs confirmation once a build runs.
- **TO VERIFY** — must be measured in a real build/device run before any claim is made.

---

## 0. Working-environment constraint (read this first)

The sandbox where this audit ran has **no JDK, no Android SDK, no Gradle distribution, and no
access to `dl.google.com`, `services.gradle.org`, `repo1.maven.org` or `raw.githubusercontent.com`**
(VERIFIED: `java`, `gradle`, `kotlinc` absent; hosts return `000`). Jetpack Compose and Room
artefacts cannot be resolved here, so **`gradle test` cannot be executed locally in this session.**

Consequences, stated plainly so nothing is over-claimed later:

1. **GitHub Actions is the only build and test verifier available.** Every result I report will be
   the actual log of an actual workflow run (`gh run view <id> --log`), not a local run.
2. The repository already runs `Android CI` on every push to any branch (VERIFIED,
   `.github/workflows/android-ci.yml`), so pushing to this feature branch is a valid verification
   loop: `testDebugUnitTest` + `assembleDebug` + `assembleRelease`.
3. A Rust/NDK toolchain is also absent here. Native code will be compiled by CI
   (`ubuntu-latest` has full network access), never by me locally.
4. Anything that needs a device — WebView interception behaviour, memory, cold-start time,
   cosmetic-filter breakage — can only be advised here and must be confirmed on hardware.
   I will not describe it as "tested" until you or CI actually report it.

I do not need the Google Drive or Supabase connectors for this project; neither is required to
build, test or ship Luminous.

---

## 1. Complete architecture overview

### 1.1 Repository shape (VERIFIED)

```
.github/workflows/android-ci.yml     build + unit tests + debug/release APK (no artifacts)
.github/workflows/debug-apk.yml      rolling `debug-latest` pre-release APK
.github/workflows/release.yml        unsigned release APK attached to a published tag
app/build.gradle.kts                 AGP 8.13.0, Kotlin 2.2.20, KSP, minSdk 26, target/compileSdk 36
app/src/main/AndroidManifest.xml     single activity, http/https VIEW intent filter
app/src/main/java/com/luminous/browser/
    MainActivity.kt                  662 lines — activity + entire browser UI + WebView host
    OnboardingScreens.kt             249 lines — consent, 4-step tour, About content
    data/BrowserDatabase.kt           52 lines — Room v1, 2 entities, 1 DAO
    data/BrowserPreferences.kt        48 lines — DataStore, 6 keys
    privacy/RequestBlocker.kt         32 lines — 29 hard-coded hostnames
app/src/test/.../SearchAddressResolverTest.kt   17 lines — 2 tests, the whole test suite
app/src/main/res/                   one vector icon, styles.xml, network_security_config.xml
README.md                           42 lines
```

**Total Kotlin: 993 lines of application code + 17 lines of test code.**

### 1.2 Runtime topology (VERIFIED by reading the code)

```
MainActivity.onCreate
  ├── BrowserDatabase.get(this)          Room singleton, "luminous.db"
  ├── BrowserPreferences(this)           DataStore, "browser_preferences"
  ├── RequestBlocker()                   plain object, process-scoped, in-memory counters
  └── setContent { LuminousBrowser(...) }   one giant @Composable owning all UI state

LuminousBrowser (≈400 lines, 14 remember states)
  ├── settings  ← DataStore Flow (collectAsState)
  ├── bookmarks ← Room Flow
  ├── history   ← Room Flow
  ├── tabs: SnapshotStateList<BrowserTab>   BrowserTab is a data class with `var` fields
  ├── overlay: enum {NONE, TABS, BOOKMARKS, HISTORY, PRIVACY, SETTINGS, ABOUT, MORE}
  ├── webView: WebView?                     SINGLE instance for ALL tabs
  └── bottom-sheet overlays rendered inside a `when(overlay)`

BrowserWebView (AndroidView)
  └── factory: builds one WebView, installs WebViewClient + WebChromeClient + DownloadListener
        shouldInterceptRequest → blocker.shouldBlock(url, ads, trackers)  // 204 empty response
```

There is **no ViewModel, no repository layer, no navigation graph, no DI, no theme module, no
string resources, and no UI/state separation**. `MainActivity.kt` is the browser.

### 1.3 State handling problems that directly constrain the redesign

| # | Finding | Impact | Evidence |
|---|---------|--------|----------|
| A1 | `BrowserTab(id, var url, var title, val privateMode)` is a **data class with mutable `var` fields** held in a `SnapshotStateList`. Mutating `tab.url` does **not** notify Compose. | Recompositions happen only because *other* state fields (`address`, `webView`, `overlay`) change at the same time. Tab titles/URLs in the tab switcher can render stale. Any refactor inherits this trap. | `MainActivity.kt:66`, `:110`, `:322` |
| A2 | Only **one WebView exists at a time**. `selectedId = tab.id; webView = null` forces `AndroidView` to dispose and rebuild. | **Switching tabs reloads the page and destroys the back/forward history.** `onRelease` also calls `view.destroy()`. "Multiple tabs" is therefore really "one tab plus saved URLs". | `:322`, `:500-505` |
| A3 | Tabs live in `remember { mutableStateListOf(...) }`. | Tabs are lost on process death (backgrounded app killed by the OS). No `SavedStateHandle`. | `:99` |
| A4 | `configChanges="orientation|screenSize|keyboardHidden"` avoids activity recreation, which hides A2/A3 during rotation but not during process death. | Layout code never had to be configuration-aware, so there is no responsive logic anywhere. | `AndroidManifest.xml:16` |
| A5 | All user-visible text is inline Kotlin string literals. | No `strings.xml` ⇒ no localisation, no pluralisation, `supportsRtl="true"` is decorative. | throughout |
| A6 | No `onRenderProcessGone` handler on the `WebViewClient`. | When the renderer is killed under memory pressure the app is taken down with it (this is the documented default for `WebView`). | `:390-400` |
| A7 | `CookieManager` accept-flag is flipped process-wide to enter/leave private mode, then restored to `true` in `onRelease`. | Correct only while exactly one WebView exists. It breaks the moment tabs keep live WebViews (which A2's fix requires), and it does not isolate anything. | `:376-382`, `:498-503` |

---

## 2. Current feature inventory

Status legend: **works** = implemented and reachable; **partial** = implemented with a real gap;
**stub** = present but not wired; **missing**.

| Feature | Status | Notes (VERIFIED) |
|---|---|---|
| Address + search combined field | works | `resolveUrl()` heuristic: explicit scheme → address; contains dot and no space → `https://` + input; else search URL for 4 engines |
| Search engines: DuckDuckGo, Google, Bing, Brave | works | `settings.searchEngine`, persisted |
| Navigation, back/forward | partial | Works **per WebView**; back/forward is lost on tab switch (A2) and there is no history stack after process death |
| Reload / stop | works | Single button toggles on `isLoading` |
| Secure-connection indicator | partial | A lock icon shown when the URL starts with `https://` — a *string test*, not a verified certificate state. Honest but weak. |
| Page find | works | `findAllAsync` / `clearMatches` |
| Share / copy URL | works | `ACTION_SEND`, `ClipData` |
| Downloads | partial | `DownloadListener` → `DownloadManager` only. No downloads list, no progress, no cancel, no private-mode handling |
| Multiple tabs | partial | See A2 — switching reloads |
| Private tabs | partial | Excluded from Room history, `LOAD_NO_CACHE`, cookie/storage cleared at boundaries. **Not isolated** (shared cookie jar) |
| Bookmarks | works | Room, add/remove, list, address-bar toggle |
| History | partial | Room, non-private only, hard `LIMIT 80`, no per-entry delete, no search, cleared only wholesale |
| Desktop site | works | UA swap + reload |
| External URI handling | works | Non-http(s) scheme → `ACTION_VIEW` |
| TLS strictness | works | `onReceivedSslError` → `handler.cancel()` |
| Safe Browsing | works | `safeBrowsingEnabled = true`, `onSafeBrowsingHit` → `backToSafety` |
| Privacy consent | works | Checkbox-gated screen, persisted |
| Interactive onboarding | works | 4 steps, interaction-gated, persisted |
| Data clearing | partial | History + cookies + `WebStorage` only. Bookmarks and cache survive; no per-category UI |
| Ad/tracker blocking | **stub-grade** | 29 hostnames, no allowlist wiring (see §4) |
| Per-site protection | missing | `allowlistedHost` parameter exists but **no caller ever passes it** |
| Website allowlist | missing | No storage, no UI |
| Filter-list management | missing | No download, no cache, no update, no status |
| Cosmetic filtering | missing | No CSS injection |
| Popup/redirect protection | partial | Only `javaScriptCanOpenWindowsAutomatically=false`, `setSupportMultipleWindows(false)` |
| Privacy dashboard | partial | Bottom sheet with session counters that can display stale values (§4) |
| Settings sections | partial | 3 switches + 5 links in one sheet |
| Appearance/themes | missing | Dark only, hardcoded palette |
| Shortcuts / frequently visited | missing | History data exists but is never aggregated into tiles |
| Responsive/tablet layout | missing | One fixed phone column, `Arrangement.SpaceBetween` toolbar |
| Accessibility | partial | 38 dp tap targets (below the 48 dp guideline), no semantics beyond icon descriptions |
| VPN | honest absence | Reads "no provider or tunnel included" — correct, keep it |

---

## 3. Current UI assessment

The existing direction — graphite (`#0C0E0D`), warm brass accent (`#D3B47B`), serif "L" mark,
editorial left-aligned start page — is coherent and already close to the requested identity.
The redesign is therefore **an evolution, not a repaint**: keep the palette family and the
editorial voice, replace the *structure*.

What is genuinely good and should survive:

- A deliberate, non-generic start page (no centred orb, no card grid).
- Honest privacy copy (§1.3 of the README is unusually candid; keep that tone).
- Consent screen and tour already interactive.

What does not hold up as a premium browser:

1. **Toolbar logic is inverted.** Back/forward/reload/home/share live in a *separate bottom bar*
   that only appears when a page is loaded, while the top bar carries brand + address + shield +
   tabs + overflow. On a tall phone the primary navigation is at the bottom (good), but
   it duplicates nothing and there is no top-level back affordance in landscape or on tablets.
2. **The bookmark affordance appears only when the address field is empty** (`else if` branch),
   i.e. exactly when there is no page to bookmark. This is a real logic bug and a visibly broken
   control.
3. **No protection visibility on the start page**: no per-page count, no global count, no list
   status. The requested "privacy protection status + real statistics" is absent where it matters.
4. **Tab switcher is a bottom sheet list** of title/URL rows with no preview, no active-tab
   highlight beyond a background tint, and — because of A2 — no live page behind it.
5. **Settings is a sheet**, not a screen: no sections for downloads, appearance, about, filter
   lists; no scroll affordance; `heightIn(max = 440.dp)` truncates lists.
6. **No responsiveness.** No `WindowSizeClass`, no breakpoints, no landscape composition. On a tablet
   the phone layout is simply stretched to 1280 dp.
7. **Visual system is ad hoc.** Spacing values are literal (`9.dp`, `13.dp`, `47.dp`, `66.dp`), three
   radii are used inconsistently (9/13/14/15/16/26 dp), typography is set inline per call site
   (`formatted as fontSize = 14.sp, fontWeight = ...`). There is no token file, so consistency will
   not survive growth.
8. **App icon** is a single 48 dp vector used directly as `android:icon` (no adaptive icon, no
   mipmap density buckets) — it will look soft/cropped on launchers.
9. **No splash handling** for API 31+, no `enableEdgeToEdge()`, no predictive-back animation.

Verdict: the visual *language* is worth keeping; the *information architecture* must be rebuilt.
This is a re-architecture of the Compose layer behind the same WebView primitives, not a rewrite
of the browser engine.

---

## 4. Exact limitations of `RequestBlocker.kt`

Full file is 32 lines. Every limitation below is VERIFIED by reading it and its only caller.

```kotlin
class RequestBlocker {
    private val adHosts = setOf( /* 15 hostnames */ )
    private val trackerHosts = setOf( /* 14 hostnames */ )
    @Volatile var adsBlocked = 0; private set
    @Volatile var trackersBlocked = 0; private set
    fun shouldBlock(url, adsEnabled, trackersEnabled, allowlistedHost: String? = null): Boolean
}
```

### 4.1 Capability limits

| Limitation | Detail |
|---|---|
| **29 rules total** | 15 ad + 14 tracker hostnames. No paths, no regex, no wildcards. |
| **Host-only matching** | `host == rule \|\| host.endsWith(".$rule")` — the boundary logic is actually *correct* (a genuine strength), but it is the only matcher that exists. |
| **No URL/path rules** | `example.com/ads/*` is unexpressible. Most modern ad path rules are therefore unblockable. |
| **No resource-type filtering** | Cannot say "block scripts from X but allow images". |
| **No first/third-party distinction** | Cannot block "third-party only", the single most valuable heuristic for keeping first-party sites working. |
| **No exception (`@@`) rules** | Cannot express "block tracker T everywhere except on login.example.com". |
| **No `$document`, `$popup`, `$xhr`, `$csp`, `$removeparam` support** | The most common breakage-prevention and popup-protection rule types are absent. |
| **No cosmetic filtering** | Cannot hide leftover ad containers, so blocked slots leave visible holes. |
| **No `allowlistedHost` wiring** | The parameter exists; `MainActivity.kt:395` calls `shouldBlock(url, s.adBlocking, s.trackerBlocking)` — **the allowlist branch is dead code**. |
| **No list update path** | The set is compiled into the APK; a new ad domain requires a new release. |
| **No per-site state** | Nothing is remembered per hostname, so "disable for this site" cannot be implemented without new storage. |

### 4.2 Correctness bugs (these matter more than the coverage gap)

1. **Main-frame requests are intercepted and replaced with an empty 204.**
   `shouldInterceptRequest` is invoked for main-frame `GET` navigations, not just subresources.
   Because the current code never checks `request.isForMainFrame`, navigating *to* a blocked
   hostname (clicking an ad landing link, typing `doubleclick.net`) yields a blank document with
   no error and no explanation. This is a user-visible defect today.
2. **Non-`GET` methods are not excluded.** `shouldInterceptRequest` is only called for GET, so the
   practical risk is low, but the decision function has no method in its signature at all — a
   future caller has no way to be correct.
3. **Counters are not atomic.** `adsBlocked++` on a `@Volatile Int` is a read-modify-write.
   `shouldInterceptRequest` runs on **multiple background threads**, so increments are lost under
   concurrency. The number shown to the user is systematically lower than reality.
4. **Counters are not observable by Compose.** They are plain fields. The privacy sheet reads
   `blocker.adsBlocked.toString()` during composition; nothing invalidates composition when the
   value changes, so the dashboard shows whatever the value was when the sheet last happened to
   recompose. Given rule 12 ("never display fake privacy statistics"), **this is the single most
   serious issue in the file**: the dashboard currently displays stale numbers as if they were live.
5. **Counting has no page/tab/session attribution.** One global counter, shared by private tabs,
   never persisted, never reset, with no per-page figure.
6. **No exam-vs-block distinction beyond the increment.** Not a bug today, but the code path has
   no place to record "examined, allowed", which the requested dashboard needs.
7. **Response body is wrong for the resource type.** A 204 with `text/plain` for an image, script
   or font is not what the consumer expects; site JS often logs errors, and some frameworks
   treat it as a failed load. Empty-but-typed responses (or a transparent 1×1 pixel for images)
   are more compatible.
8. **`Uri.parse` makes the blocker an Android class**, so the filtering logic cannot be unit tested
   on the JVM. That is precisely why the only test in the project is `resolveUrl`, which lives in a
   composable file.
9. **Unused parameter drift.** `allowlistedHost: String? = null` plus a `.contains('.')` guard means
   a single-label host (`localhost`, and any intranet name) is never blockable — fine — but the
   guard is also applied to the allowlist check, silently disabling allowlisting for such hosts.

### 4.3 Why the current blocker is insufficient (the argument in one paragraph)

A professional browser does not ship a hand-curated domain list; it ships a *filter engine* and
*maintained subscriptions*. EasyList's ad-server section alone is ~1 MB of text and the published
EasyList file is several times that, with tens of thousands of rules including path, type,
third-party and exception rules; EasyPrivacy is comparable. The bundled ruleset is 29 entries —
roughly **three orders of magnitude** short — and, unlike a subscription, it cannot improve without
an app release. In practice this means Luminous today blocks a small, well-known minority of ad
requests: enough to be visible on a handful of major sites, far from enough to be a "privacy
browser". The fix is not more hostnames; it is a real rules engine plus a signed-off update path.
(EasyList/uAssets sizes above VERIFIED via the GitHub API during this audit.)

---

## 5. Brave `adblock-rust` — feasibility report

### 5.1 Verified facts

| Question | Finding | Confidence |
|---|---|---|
| Licence | **MPL-2.0** (file-level copyleft; no obligation on *our* files; obligations apply to modified MPL files) | VERIFIED (`api/repos/brave/adblock-rust` → `license.spdx_id`) |
| Maintenance | Actively developed; latest tag **v0.13.6** (2026-11-17), pushes within hours | VERIFIED |
| Language / build | Rust, `edition 2021`, pinned toolchain **1.100**, crate name `adblock` | VERIFIED (`rust-toolchain.toml`, `Cargo.toml`) |
| Android support | No official Maven artefact and no Android-specific crate; integration is **JNI by hand**. `brave/adblock-rust-ffi` exists but was last pushed **2023-12-05** — stale, not something to depend on | VERIFIED |
| Prior art on Android WebView | Multiple current projects embed it exactly this way, e.g. `egeeuzun/orbit` (NDK + `cargo-ndk`, `.so` in `jniLibs`), `abidhasansojib/onyx-browser`, `jayeshbcodes/quiettv-browser` | VERIFIED |
| Native library size | Stripped + LTO + `panic=abort`: **arm64-v8a 3.21 MB**, **armeabi-v7a 2.25 MB**, **x86_64 3.41 MB** | VERIFIED (`orbit/app/src/main/jniLibs/*/libadblock_jni.so` sizes) |
| Threading | Default crate features give a `Send + Sync` engine; the `single-thread` feature must **not** be enabled if the engine is shared across the WebView's intercept threads | VERIFIED (crate README + orbit's Cargo comment) |
| Serialisation | Flatbuffer `DAT` cache with versioned format (currently v7); lets you skip re-parsing on launch | VERIFIED (CHANGELOG 0.13.3–0.13.4) |
| Feature set | Network blocking, cosmetic filtering, resource replacement, hosts syntax, uBO syntax extensions incl. `$to=`, iOS content-blocker conversion | VERIFIED (README) |
| ABI packaging | AGP `abiFilters` / ABI splits supported; universal APK would grow ~8.8 MB, per-split ~3.5 MB | EXPECTED |
| Gradle integration | `Exec` task invoking `cargo-ndk` + `jniLibs.srcDir`, or committed pre-built `.so` (devices work without Rust installed) | VERIFIED (both patterns exist in prior art) |

### 5.2 What it does *not* magically solve

- **WebView still decides what reaches `shouldInterceptRequest`.** No interception for `blob:`,
  `data:`, in-renderer `fetch` to a same-origin proxy, WebSocket upgrades, or requests a service
  worker makes where WebView does not surface them. Coverage is good, not total.
- **Cosmetic filtering needs a script-injection path.** `WebViewCompat.addDocumentStartJavaScript`
  exists (see below) but has to be implemented and its selector output trimmed to a safe subset.
- **The engine is a parser/matcher, not a subscription manager.** Download, validate, cache,
  roll back, expiry and UI are ours to build.
- **Filter-list licensing.** EasyList is CC BY-SA 3.0 / GPLv3; uBO's `uAssets` lists are GPL-3.0.
  **Recommendation: never bundle list text in the APK**; download on demand, keep lists in app
  private storage, and ship attribution + licence notices in About/THIRD_PARTY. That keeps the
  app's own licence position clean and lets lists update without releases.

### 5.3 Verified platform capabilities that make the design work

All checked in `androidx.webkit`'s public API surface (`androidx/androidx` repo, `current.txt`):

- `WebViewFeature.DOCUMENT_START_SCRIPT` + `WebViewCompat.addDocumentStartJavaScript(webView, script, allowedOriginRules)`
  → correct-timing cosmetic injection, per-origin scoping, no `evaluateJavascript` race.
- `WebViewFeature.MULTI_PROFILE`, `ProfileStore.getInstance()`, `getOrCreateProfile(name)`, `WebViewBuilder.setProfile`,
  `WebViewCompat.setProfile(webView, name)`, `Profile.getCookieManager()` / `getWebStorage()`
  → **genuinely isolated private tabs** (separate cookie jar and storage) on WebView providers that
  support it, with a feature check for graceful fallback. This directly retires the
  "shared cookie storage" caveat in today's README.
- `WebViewCompat` also offers `setWebViewRenderProcessClient` (recover instead of dying when the
  renderer is killed, fixing A6), `HeaderInterceptor`, `WebViewBuilder`, `Profile`.

`androidx.webkit` is Apache-2.0, Google-maintained and small — the one new dependency I recommend.

### 5.4 Verdict

**Feasible, and the strongest option.** Recommended integration shape:

```
rust/adblock-jni/                 Cargo crate: cdylib, jni 0.21, adblock 0.13.6
  Cargo.toml                      default-features, NO `single-thread`; Mutex<Engine>
  src/lib.rs                      ~10 extern "C" JNI fns:
                                    new(), fromDat(bytes) → bytes, addList(text) → rules,
                                    checkNetwork(url, sourceHost, resourceType, thirdParty) → decision,
                                    cosmeticResources(url) → JSON, serialise() → bytes
app/src/main/jniLibs/{arm64-v8a,armeabi-v7a,x86_64}/libadblock_jni.so
```

Two build modes, both supported:

- **CI-built** (preferred for trust): `setup-android` + NDK `r27` + `dtolnay/rust-toolchain` +
  `cargo-ndk` step in each workflow, `Exec` task wired to `preBuild`. Adds roughly 3–6 min of CI
  time per workflow.
- **Committed `.so`** (fallback, what the prior art does): builds work on machines without Rust,
  at the cost of opaque binaries in Git. I would only commit them if CI Rust builds prove flaky —
  and the repo's `.gitignore` philosophy prefers generated artefacts out of Git.

`jniLibs` are never touched by R8 and are stored uncompressed-in-APK only if
`android:extractNativeLibs` requires it; AGP 8.x defaults keep them compressed in the APK but
mapped at install (`useLegacyPackaging=false`), so the on-device footprint equals the sizes above.

---

## 6. Alternative ad-blocking architectures

| # | Architecture | Coverage | Effort | Risk | Verdict |
|---|---|---|---|---|---|
| A | **`shouldInterceptRequest` + native `adblock-rust` JNI** | High: full uBO syntax, cosmetic, `@@`, types, third-party | Medium–high (Rust crate ~400 lines + Kotlin facade) | CI toolchain, ABI packaging, MPL notice | **Recommended** |
| B | `shouldInterceptRequest` + hand-written Kotlin engine (domain hash set + small regex set) | Medium (~60–75% of EasyList effect; cosmetic requires own selector engine) | High (3–6k lines to build *and* maintain forever) | Long-term maintenance, subtle matcher bugs, per-request cost of many regexes | Fallback only |
| C | Bundled curated hosts list (expanded version of today) | Low (~15–25%) | Trivial | Cannot express paths/popups; permanent release-lag | Keep as last-resort degraded mode |
| D | Local loopback `VpnService` HTTP proxy | Low for HTTPS (no path/type visibility without MITM), and MITM would be unacceptable | High | VPN permission scares users, battery, contradicts "no VPN claims" honesty | Reject |
| E | DNS-only blocking (`VpnService` DNS) | Low (no paths, no cosmetic) | Medium | Same VPN-scope problem | Reject |
| F | WASM `adblock-rs` inside WebView JS | n/a | — | Cannot intercept before load; blindingly slow for 100k rules | Reject |

**Recommendation: A, with C retained as an explicit, honestly-labelled fallback** for
devices where the native library is absent or the ABI is unsupported (`androidx.webkit`
feature checks + `System.loadLibrary` try/catch). Never silently present fallback numbers as if
they came from the full engine — the dashboard will state which engine is active.

---

## 7. Multi-platform feasibility report

### 7.1 Android phones + tablets — in scope now

- WebView stays. Nothing in this plan requires changing the engine.
- Tablet/landscape = composition strategy, not a port: `WindowSizeClass` (compact / medium /
  expanded), tab strip above the address bar on expanded, side-by-side layout for settings/library,
  hover + keyboard support (`onKeyEvent`, focus handling).
- `androidx.compose.material3.windowsizeclass` (or `material3-adaptive`) is the only addition needed.

### 7.2 Windows — real, but a separate build track

Facts that shape the plan (**EXPECTED** unless noted; each needs a spike before commitment):

- **Compose Multiplatform** (Apache-2.0, actively developed — VERIFIED) targets Windows through the
  JVM (`.exe`/`.msi` via `jpackage`). A *Windows* installer can only be produced on Windows, so
  that requires a `windows-latest` CI job. Android UI code cannot be reused wholesale, but shared
  *state, models, filter logic and ViewModels* can.
- **Browser engine** is the hard part; the three credible options:

  | Option | Interception fidelity | Footprint | Windows-native feel | Effort |
  |---|---|---|---|---|
  | **WebView2** (Edge runtime, preinstalled on Win10/11) via JNA/COM | Good: `AddWebResourceRequestedFilter` + `WebResourceRequested`, `CreateWebResourceResponse` | Small (runtime already present) | High | High — COM vtables through JNA, ~10 interfaces |
  | **JCEF** (`jcefmaven` / KCEF) | Good: `CefRequestHandler` + `CefResourceRequestHandler` give real interception, plus cosmetic injection | Large (>150 MB bundle) | Medium (Chromium chrome, not native) | Medium |
  | **JavaFX WebView** (what most CMP "webview" wrappers use) | **None** — no request interception, no reliable ad-blocking | Small | Medium | Low but useless for our core requirement |

  `KevinnZou/compose-webview-multiplatform` (Apache-2.0, 1k★) is a useful reference for the *Compose
  integration pattern*, but its desktop backend is JavaFX WebView, so it cannot carry our privacy
  engine. Recommendation: **WebView2 via JNA** for footprint and OS integration, JCEF as the
  fallback if the COM work proves excessive.

- **Shared privacy engine across platforms: yes.** The same Rust crate compiles for
  `x86_64-pc-windows-msvc`; the Kotlin facade and filter-list manager live in a shared module.
  Only the *host* plumbing (how a request is handed to the engine) is platform-specific.
- **Data**: separate local stores per platform (no shared cloud, consistent with the privacy stance).
  Optional future import/export as a user-controlled file.

### 7.3 iOS / macOS / web — out of scope, stated honestly

iOS requires WebKit + `WKContentRuleList` (Apple's content-blocker syntax; `adblock-rust` can
*compile* to it — VERIFIED feature) and a macOS/iOS host; neither can be built in this
environment, and a "Luminous for iOS" claim today would be false. A web version cannot block
cross-origin requests at all. Both stay in the roadmap, not the plan.

### 7.4 Migration strategy (preserves the working Android app)

```
Stage 1 (this branch)  Android only. Extract :core (pure JVM Kotlin, no Android imports):
                       URL resolution, engine facade, stats, allowlist, filter-list parsing/update.
                       :app depends on :core. Every filter test becomes a plain JUnit test.
Stage 2                Add the native engine, dashboard, redesign. Android ships and stays green.
Stage 3                Add :shared CMP module (UI-agnostic ViewModels + models) consumed by :app.
Stage 4                Add :desktop (Compose Desktop + WebView2 backend) in its own CI job,
                       gated so an Android failure never blocks Android builds and vice versa.
```

No step requires a rewrite of the Android app, and Android stays shippable after every stage.

---

## 8. Proposed redesigned interface structure

### 8.1 Design tokens (`ui/theme/`)

```kotlin
object LuminousColors {           // dark-first, light variant derived, not hand-tuned twins
    Ink      = #0B0D0C   // deep graphite app background
    Surface  = #121614   // charcoal surfaces (sheets, cards)
    Raised   = #1A201D   // elevated rows, pressed states
    Hairline = #2A312D   // 1dp borders
    Paper    = #E9EDE9   // primary text
    Muted    = #8F9793   // secondary text
    Amber    = #D3B47B   // single accent, used for state not decoration
    Shield   = #7FBF9A   // protection/secure semantics
    Danger   = #D08A7A
}
object Space   { xs=4, sm=8, md=12, lg=16, xl=24, xxl=32 }      // dp
object Radius  { sm=10, md=14, lg=20, sheet=28 }                 // dp, nothing else
object Type    { display 34/light, title 21/medium, body 14/regular,
                 label 12/medium, mono 11/medium }               // one scale, no inline fonts
```
Motion: 150 ms fade/expand for sheets, 200 ms shared-axis for screen changes, no continuous
animation on the browser surface. Tap targets ≥ 48 dp.

### 8.2 Screen map

```
Root
├── Consent (first run, unchanged intent)
├── Tour (optional, skippable, replayable)
└── Browser
    ├── TopBar            ← adaptive: compact = brand + address + shield + tabs + ⋮
    │                        expanded = horizontal tab strip above the address row
    ├── AddressBar        ← security chip (real state), editable text, bookmark toggle,
    │                        reload/stop inline while loading
    ├── Content
    │   ├── StartPage     ← brand, search field, engine chip, protection summary
    │   │                    (real counts), shortcuts/frequently-visited, library links
    │   └── WebContent    ← retained per-tab WebView host
    ├── BottomBar         ← compact only: back, forward, home, tabs, shield
    └── Modal surfaces
        ├── TabSwitcher   ← grid/list with title+domain+favicon, active marker, close,
        │                    + new tab / + private tab, private tabs visually distinct
        ├── PrivacyDashboard   ← per-site shield state, per-site toggle, per-page counts,
        │                         session + lifetime counts, list status & last update,
        │                         allowlist management, engine identifier
        ├── Settings      ← full screen, 9 sections, only working controls
        ├── Library       ← Bookmarks | History (tabs), search, per-entry delete
        ├── Downloads
        ├── Find in page  → inline find bar (existing, restyled)
        └── About
```

### 8.3 Protection model (what the dashboard states, exactly)

- **Global**: `protectionEnabled` (master), `blockAds`, `blockTrackers`, per-list enable/disable.
- **Per site**: `allowlisted | default | blocked-by-user` — three states, resolved with
  label-boundary matching (`host == entry || host.endsWith(".$entry")`), never substring.
- **Counters**: per page (reset on navigation), per session (process), lifetime (persisted,
  debounced flush). Separate "requests blocked" from "elements hidden" — never summed.
- **Engine identity**: "Full engine (N rules, M lists)" vs "Starter ruleset (29 domains)" displayed
  in About *and* on failure, so a downgrade is always visible.

---

## 9. File-by-file implementation plan

### 9.1 New pure-Kotlin module `:core` (JVM-testable, Windows-reusable)

| File | Purpose |
|---|---|
| `core/build.gradle.kts` | `kotlin("jvm")`, JUnit5, no Android dependency |
| `core/src/main/kotlin/.../url/UrlResolver.kt` | `resolveUrl()` moved out of `MainActivity.kt`; host/registrable-domain extraction without `android.net.Uri` |
| `core/.../filter/RequestDescriptor.kt` | immutable `(url, sourceHost, resourceType, isThirdParty, method, isMainFrame)` |
| `core/.../filter/BlockDecision.kt` | `Allowed / Blocked(reason, listId) / Hidden(selectors)` |
| `core/.../filter/FilterEngine.kt` | interface: `addList`, `checkNetwork`, `cosmeticFor`, `serialize`, `ruleCount` |
| `core/.../filter/NativeEngine.kt` | thin JNI binding (`external fun`), `AutoCloseable`, `Mutex`-guarded |
| `core/.../filter/StarterEngine.kt` | today's 29-domain ruleset reimplemented, `isForMainFrame` respected, used as fallback |
| `core/.../stats/BlockStats.kt` | `AtomicLong` counters + `MutableStateFlow<StatsSnapshot>`, page/session/lifetime |
| `core/.../allowlist/SiteRules.kt` | label-boundary matching, allowlist add/remove/query |
| `core/.../lists/FilterList.kt` | list metadata (id, url, title, enabled) |
| `core/.../lists/FilterListParser.kt` | validation: header sanity, rule counting, reject >N MB, reject empty/degenerate payloads |
| `core/.../lists/FilterListUpdater.kt` | `HttpURLConnection`, ETag/`If-Modified-Since`, timeouts, gzip, atomic tmp→rename, last-known-good rollback, 7-day interval |
| `core/.../lists/DatCache.kt` | engine `DAT` cache read/write, version check, corrupt→rebuild |
| `core/src/test/kotlin/...` | the whole §10 filter matrix, no Robolectric needed |

### 9.2 Native

| File | Purpose |
|---|---|
| `rust/adblock-jni/Cargo.toml` | `jni 0.21`, `adblock 0.13.6` (default features, **not** `single-thread`), `opt-level=3`, `lto`, `panic=abort`, `strip` |
| `rust/adblock-jni/src/lib.rs` | ~10 JNI entry points; `Mutex<Engine>`; JSON out for cosmetic payloads |
| `rust/adblock-jni/.gitignore` | `target/` |
| `app/src/main/jniLibs/<abi>/libadblock_jni.so` | generated by CI (or committed only if CI proves unstable) |

### 9.3 Android app layer

| File | Change |
|---|---|
| `MainActivity.kt` | shrink to `enableEdgeToEdge` + theme + `LuminousApp()`; **UI code moves out** |
| `ui/theme/{Colors,Spacing,Type,Shape,Theme}.kt` | **new** design tokens |
| `ui/LuminousApp.kt` | **new** root: consent/tour/browser routing, `WindowSizeClass` |
| `ui/browser/BrowserViewModel.kt` | **new** tab list as immutable state, per-tab nav state, `SavedStateHandle` |
| `ui/browser/TabHost.kt` | **new** per-tab WebView retention with LRU cap, `onRenderProcessGone`, private `Profile` |
| `ui/browser/WebViewHost.kt` | **new** extracted `AndroidView` factory/update/release, additive over current settings |
| `ui/browser/AddressBar.kt`, `TopBar.kt`, `BottomBar.kt` | **new**, adaptive |
| `ui/home/StartPage.kt` | **new** (replaces `HomeScreen`) + protection summary + shortcuts |
| `ui/tabs/TabSwitcher.kt` | **new** |
| `ui/privacy/PrivacyDashboard.kt` | **new**, replaces the privacy `SheetPanel` |
| `ui/settings/SettingsScreens.kt` | **new**, 9 sections |
| `ui/library/{BookmarksScreen,HistoryScreen,DownloadsScreen}.kt` | **new** |
| `ui/components/*.kt` | `SectionHeader`, `SettingRow`, `SwitchRow`, `StatTile`, `EmptyState`, `ListRow`, `Sheet` |
| `privacy/RequestBlocker.kt` | **retired** → `privacy/ProtectionController.kt` orchestrating `FilterEngine` + `BlockStats` + `SiteRules` + allowlisted origins |
| `data/BrowserDatabase.kt` | **v2**: `+site_exceptions`, `+site_stats`, `+filter_lists`, `+downloads`, `+shortcuts`; explicit `MIGRATION_1_2`, `exportSchema=true`. Existing tables untouched |
| `data/BrowserPreferences.kt` | **additive keys only**: master switch, per-list toggles, appearance, lifetime counters, last-update timestamps. No key renamed, no key removed |
| `OnboardingScreens.kt` | consent/tour text updated to describe the real engine; About gains engine identity, list versions, THIRD_PARTY notices |
| `app/build.gradle.kts` | `+androidx.webkit`, `+windowsizeclass`, `buildConfig`, `abiFilters`/splits, cargo `Exec` task, `:core` dependency |
| `app/src/main/res/values/strings.xml` | **new** — all UI text moved here |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` + foreground/background | **new** adaptive icon |
| `AndroidManifest.xml` | splash theme, `windowSoftInputMode`, keep `configChanges` (state must survive either way) |
| `.github/workflows/*.yml` | add Rust + NDK steps; keep existing triggers, artefact policy and release behaviour |

### 9.4 Sequencing inside the phases

`Phase 1 tokens + components` → `Phase 2 screens on top of an *unchanged* blocker` →
`Phase 3 engine + lists + dashboard` → `Phase 4 perf/regression` → `Phase 5 release`.
Each phase ends with a CI run and a report of the actual result.

---

## 10. Testing strategy

### 10.1 Filtering (JVM unit tests in `:core`, no device, no Robolectric)

- Known ad hosts (`doubleclick.net`, `googlesyndication.com`) → blocked.
- Known tracker hosts (`google-analytics.com`, `connect.facebook.net`) → blocked.
- Subdomain matching (`a.b.doubleclick.net`) and **boundary safety**
  (`notdoubleclick.net`, `doubleclick.net.example.com` → allowed).
- Unrelated first-party hosts and normal site assets → allowed.
- Main-frame navigation to a blocked host → **allowed** (regression test for bug §4.2.1).
- `@@` exception rules and per-site allowlist override → allowed.
- Resource-type and third-party rules (script blocked, image of the same host allowed).
- Invalid/empty/garbage URLs, `javascript:`, `blob:`, `data:`, IPv6 literals, uppercase host, trailing dot.
- List parsing: CRLF, comments, hosts-file syntax, duplicate rules (counted once), oversized list
  rejection, truncated payload rejection.
- Updater: 304 Not Modified, 500 error, timeout, corrupt body → **previous list retained**.
- Stats: concurrent increments from N threads equal N (this test fails today), snapshot isolation,
  no double-count on repeated `checkNetwork` of the same decision.

### 10.2 Browser regression (instrumented, plus manual checklist until a device is available)

Search/navigation, back/forward after tab switch, tab create/close/switch **without reload**,
private tab isolation (cookies not shared when `MULTI_PROFILE` is supported), bookmarks CRUD,
history recording/clearing and private exclusion, downloads, engine selection persistence,
protection toggles persistence, allowlist persistence across restart, Room 1→2 migration.

### 10.3 Privacy verification

- Grep-based CI guard: no analytics SDK, no new `INTERNET`-using service, no URL/host logging.
- Assert private URLs never reach the history DAO (test on the ViewModel).
- Assert filter-list updates send only the list request (no cookies, no referrer, no visited URLs).
- Assert TLS `onReceivedSslError` still cancels (code-level regression test).
- Assert the dashboard cannot render a count that did not come from a `BlockDecision`
  (counters are only incremented where a decision is returned).

### 10.4 Build verification

`Android CI` must stay green for `testDebugUnitTest + assembleDebug + assembleRelease` on every
push; `debug-apk.yml` produces the installable APK; `release.yml` unchanged. If Rust is added,
add an explicit check that all three ABIs are present in the APK (`unzip -l | grep lib/`) and fail
the build otherwise. **All results reported to you will be quoted from `gh run view` logs.**

---

## 11. Risks and expected performance impact

| Risk | Severity | Mitigation |
|---|---|---|
| Cannot build/test locally in this session — feedback loop is CI-only (≈5–12 min per iteration, more with Rust) | Medium | Batch changes per phase; run `Android CI` before merging anything; quote logs |
| Rust CI toolchain (NDK download, `cargo-ndk`, target install) adds fragility to 3 workflows | Medium | Pin toolchain (`1.100`) and NDK version; cache-free steps like the existing setup; documented fallback to committed `.so` |
| APK growth: +8.8 MB universal, ~+3.5 MB per ABI split | Medium | Enable ABI splits; keep `debug-latest` universal for convenience |
| WebView interception gaps (`blob:`, service workers, main-frame redirects, prefetch) | High (expectation management) | Document precisely; never claim "complete" blocking; dashboard shows engine + list state |
| Site breakage from cosmetic filtering or over-broad rules | High | Ship EasyList + EasyPrivacy + uBO `unbreak`/`quick-fixes` from day one; cap injected selectors; per-site off switch reachable in two taps |
| WebView per tab memory (~25–40 MB each) if tabs keep live WebViews | High | LRU cap (active + N recent), unload the rest with URL restore; measure on 2 GB device |
| Engine memory with 4 lists (expect 15–35 MB) | Medium | DAT cache + memory-mapped load; measure and report real numbers, not estimates |
| Room migration bug destroys user bookmarks/history | High | Explicit `MIGRATION_1_2`, additive tables only, `exportSchema`, migration test with a real v1 database file |
| MPL-2.0 / GPL filter-list licensing | Medium | `THIRD_PARTY.md`, in-app attribution, engine source reference, no list text redistribution |
| Two `WebViewClient` behaviours regress (TLS cancel, Safe Browsing) | High | Keep the existing handlers verbatim when extracting `WebViewHost`, with a written test checklist |

**Expected performance direction (to be measured, not assumed):**

- Cold start: +50–150 ms to load a cached DAT engine; **+0 ms** if the engine initialises
  lazily on the first navigation, off the main thread. Plan: lazy init on a background dispatcher.
- Per-request cost: a few microseconds per match; runs on WebView's intercept thread, not the UI thread.
- Filter-list parsing (first run, ~120k rules): one-time, off-main-thread, progress surfaced in the
  dashboard; subsequent launches load the cached DAT.
- UI: the redesign *reduces* recomposition pressure by replacing the monolithic composable with
  scoped state per screen, and increases it slightly with per-tab WebView retention — net effect to
  be measured, not claimed.

---

## 12. Decisions I need from you before Phase 1

1. **Filtering architecture** — confirm **A** (native `adblock-rust` via JNI + Kotlin facade +
   starter fallback). Alternative surface area: pure Kotlin engine (B), far more work, lower coverage.
2. **Native build mode** — CI-built `.so` (clean Git, slower CI) or committed `.so` (fast, opaque
   binaries in the repo). I recommend CI-built, with the committed path as a documented fallback.
3. **Sequencing** — redesign first with the current 29-domain blocker, *or* engine first and UI on
   top of real data. I recommend **Phase 1 tokens → Phase 2 screens → Phase 3 engine** as the
   project plan states, because the dashboard design depends on knowing which fields the engine can
   actually populate, and the tokens unblock everything.
4. **Private tabs** — adopt WebView multi-profile (`ProfileStore`) where supported (real isolation,
   honest fallback text where not), or keep today's clear-on-boundary behaviour. I recommend
   adopting it with a feature check.
5. **Windows timing** — start the WebView2/JCEF spike after Android Phase 3, or in parallel with a
   separate branch. I recommend after Phase 3, so the shared `:core` surface is stable first.

Nothing in Phase 1 requires decisions 1–3 to be *implemented*, so I can begin the design-system
extraction as soon as you approve the direction.
