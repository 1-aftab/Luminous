# Luminous

**Browse beyond the noise.** A privacy-minded Android browser prototype built with Kotlin, Jetpack Compose, Android WebView, Room, and DataStore.

## CI and downloadable releases

`Android CI` runs tests and debug/release builds on GitHub's ephemeral runner. It does not upload Actions artifacts or save Gradle caches, and removes temporary build output after the run.

`Publish latest installable debug APK` runs for each branch push (and can be started manually). After unit tests pass, it builds the Android **debug** variant, which Gradle signs automatically with a debug key, then replaces the APK and SHA-256 checksum on the rolling [`debug-latest` pre-release](https://github.com/1-aftab/Luminous/releases/tag/debug-latest). This APK installs without you signing it. As the CI debug signing key may differ between runs, Android may require uninstalling an older debug build before installing a newer one. The debug package has the `.debug` application ID and is separate from the production app. APKs are stored as GitHub Release assets, not Actions artifacts.

`Publish Android APK to Release` runs when a GitHub Release is published. It checks out the release tag, runs unit tests, builds the minified **release** APK, verifies the package ZIP, creates a SHA-256 checksum, and attaches an explicitly named **unsigned** APK plus checksum to that release. The APK is unsigned so you can sign it yourself in Termux with your own debug key. Keep your signing key private and backed up; updates to that production package must always be signed with the same key.

Create a semantic version release such as `v1.0.0` from the merged source. The APK's `versionName` comes from that tag. To install it, sign the downloaded `Luminous-v1.0.0-unsigned.apk` locally first; Android will not install an unsigned APK. Keep your signing key private and backed up. A debug-key signature is suitable for personal testing, but updates must always be signed with the same key.

## Run locally

Requirements: JDK 17, Android SDK platform 36 and build tools, and Gradle 8.13.

```sh
gradle --no-daemon clean testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. The repository does not commit generated APKs.

## Current implementation

- First-launch privacy consent that plainly explains what the app stores locally, what websites/search providers receive, and the limits of private tabs and the small built-in filter list.
- A short, repeatable interactive tour for search, tabs, protection controls, and bookmarks; an in-app About section describes the actual engine, privacy boundaries, and the VPN provider requirement.
- A Pearl & Gold visual system in matched light and dark schemes (Light / Dark / System selector, persisted in DataStore): pearl canvas with white cards and deep gold text by day, charcoal canvas with graphite cards and warm gold by night, both verified for WCAG AA contrast by unit test. Editorial left-aligned start page and card-led library instead of a generic dashboard.
- Compose dark-first browser UI with a combined address/search field and selectable DuckDuckGo, Google, Bing, or Brave Search.
- WebView page navigation, back/forward/reload/stop, share/copy URL, secure-connection indicator, page find, download handoff to Android DownloadManager, and external URI handling.
- Multiple switchable tabs and private tabs. Private tabs are omitted from history, disable cookies/storage while active, and clear WebView cookies/storage/cache when leaving the private WebView.
- Bookmarks and non-private browsing history stored locally in Room; ad/tracker preferences, search engine, desktop-site, and theme settings persist in DataStore.
- Local request filtering for a small bundled set of ad/tracker domains, a per-session count, and explicit protection settings. No browsing analytics or remote filtering service.
- Strict TLS handling (certificate errors are cancelled), Safe Browsing support, mixed-content blocking, file/content access disabled, and web permission requests denied by default.
- A VPN explanation that does not claim a connection: no provider, tunnel, or server is bundled.

## Deliberate limitations

This is a functional foundation, not yet a Play Store-complete browser. The built-in blocking rules are a **small, static starter list**, not a maintained filter-list subscription; blocking counts are session-only and are not a complete measurement of blocked data. WebView's cookie manager is process-global, so entering/leaving private mode clears shared cookie/storage state rather than offering isolated cookie profiles. Download controls beyond Android's DownloadManager notification are not exposed yet. File upload, permissions UI, custom blocklists/allowlists, export/import, offline pages, reader mode, VPN provider integration, and comprehensive tablet-specific navigation are not implemented. No fake VPN status or servers are presented.

All browsing state remains on-device, and private pages are not added to the Room history. No cloud account, telemetry, or sync is configured.
