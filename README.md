# Luminous

**Browse beyond the noise.** A privacy-minded Android browser prototype built with Kotlin, Jetpack Compose, Android WebView, Room, and DataStore.

## Build without consuming GitHub artifact storage

The `Android CI` workflow builds and tests on GitHub's ephemeral runner. It intentionally:

- does **not** use GitHub Actions cache;
- does **not** upload APKs, build reports, or other artifacts;
- removes the temporary Gradle and APK build output before the runner exits.

This keeps the repository and Actions artifact/cache storage free of generated binaries. The trade-off is deliberate: Actions reports whether the build passed, but there is no APK download attached to the run. To keep a build, build it locally or choose a release/storage destination separately.

## Run locally

Requirements: JDK 17, Android SDK platform 36 and build tools, and Gradle 8.13.

```sh
gradle --no-daemon clean testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. The repository does not commit generated APKs.

## Current implementation

- Compose dark-first home and browser UI with a combined address/search field and selectable DuckDuckGo, Google, Bing, or Brave Search.
- WebView page navigation, back/forward/reload/stop, share/copy URL, secure-connection indicator, page find, download handoff to Android DownloadManager, and external URI handling.
- Multiple switchable tabs and private tabs. Private tabs are omitted from history, disable cookies/storage while active, and clear WebView cookies/storage/cache when leaving the private WebView.
- Bookmarks and non-private browsing history stored locally in Room; ad/tracker preferences, search engine, and desktop-site setting persist in DataStore.
- Local request filtering for a small bundled set of ad/tracker domains, a per-session count, and explicit protection settings. No browsing analytics or remote filtering service.
- Strict TLS handling (certificate errors are cancelled), Safe Browsing support, mixed-content blocking, file/content access disabled, and web permission requests denied by default.
- A VPN explanation that does not claim a connection: no provider, tunnel, or server is bundled.

## Deliberate limitations

This is a functional foundation, not yet a Play Store-complete browser. The built-in blocking rules are a **small, static starter list**, not a maintained filter-list subscription; blocking counts are session-only and are not a complete measurement of blocked data. WebView's cookie manager is process-global, so entering/leaving private mode clears shared cookie/storage state rather than offering isolated cookie profiles. Download controls beyond Android's DownloadManager notification are not exposed yet. File upload, permissions UI, custom blocklists/allowlists, export/import, offline pages, reader mode, VPN provider integration, and comprehensive tablet-specific navigation are not implemented. No fake VPN status or servers are presented.

All browsing state remains on-device, and private pages are not added to the Room history. No cloud account, telemetry, or sync is configured.
