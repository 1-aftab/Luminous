# Luminous

**Browse beyond the noise.** A privacy-minded Android browser prototype built with Kotlin, Jetpack Compose, Android WebView, Room, and DataStore.

## CI and downloadable releases

`Android CI` runs tests and debug/release builds on GitHub's ephemeral runner. It does not use Actions caches or upload workflow artifacts, and removes temporary build output after the run.

`Signed Android release` runs when a `v*` tag is pushed. It builds and tests a minified **release** APK, signs and verifies it, creates a SHA-256 checksum, and attaches both files to a GitHub Release. Release assets do use GitHub Releases storage; they are intentionally separate from Actions artifact storage.

### Configure release signing once

Android updates must keep using the same private signing key. Create and securely back up your own keystore, then add these repository Actions secrets (never commit the keystore or share its passwords in chat):

- `ANDROID_RELEASE_KEYSTORE_BASE64` — base64-encoded keystore file
- `ANDROID_RELEASE_STORE_PASSWORD`
- `ANDROID_RELEASE_KEY_ALIAS`
- `ANDROID_RELEASE_KEY_PASSWORD`

Example to generate a key and encode it locally (keep the `.jks` file and passwords in a secure backup):

```sh
keytool -genkeypair -v -keystore luminous-release.jks -alias luminous -keyalg RSA -keysize 3072 -validity 10000
base64 -w0 luminous-release.jks
```

Add the four values under **Repository Settings → Secrets and variables → Actions**. Once configured and the change is merged, push a version tag such as `v1.0.0`; the workflow publishes a signed installable APK and checksum. The workflow fails rather than publishing an unsigned APK if signing secrets are missing or incomplete.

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
