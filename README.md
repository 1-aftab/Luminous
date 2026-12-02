# Luminous

**A quieter way to browse.** Luminous is an open-source Android browser with a minimal monochrome interface, local browsing library, and privacy limits stated plainly.

## Download

- [Latest automatically signed installable APK](https://github.com/1-aftab/Luminous/releases/tag/luminous-latest)
- [Production releases](https://github.com/1-aftab/Luminous/releases)

The latest testing build is signed automatically by Android's development build tooling. The signing key may differ from one CI build to another, so Android can require you to remove an older testing install before installing a newer one. Production release APKs are deliberately unsigned so you can sign them with your own private key; keep that key backed up and use the same key for every production update. CI does not upload APKs as Actions artifacts or save Gradle caches.

The app displays a short version such as `1.0`; release tags can retain full semantic versions (for example, `v1.0.0`).

## Product documentation

The responsive static documentation site is in [`docs/`](docs/index.html). To publish it with GitHub Pages, choose **Settings → Pages → Deploy from a branch**, select `main` and the `/docs` folder, then save. The content has no external font or analytics dependencies.

## Interface and appearance

- Minimal start page with centered LUMINOUS wordmark and a short status line.
- One persistent search/address field at the bottom, with settings, privacy protection, tabs, and browser navigation controls.
- Black and white monochrome themes, selectable in Settings and persisted on device.
- First-launch consent screen explaining what the browser and websites can see.
- No interactive tutorial.
- A compact, custom L-and-light logo in monochrome.

## Browser capabilities

- Android System WebView for websites and DuckDuckGo, Google, Bing, or Brave Search for queries.
- Multiple normal and private tabs; back/forward/reload, page find, share/copy address, and Android DownloadManager handoff.
- Local bookmarks and non-private browsing history stored with Room; preferences stored with DataStore.
- EasyList, Fanboy's Annoyance, and EasyPrivacy matching and cosmetic filtering via a vendored Brave-derived native ad-block engine, with local list caching and daily HTTPS refresh when available. WebView still lacks some Chromium/Brave interception and extension capabilities; this is not Brave-equivalent protection.
- Optional app-scoped DNS-over-HTTPS through Android `VpnService`. It routes DNS for Luminous only to the chosen resolver; ordinary website traffic goes directly to its destination. Android displays the VPN indicator and this can conflict with another VPN.
- TLS certificate errors are cancelled, mixed content is blocked, file/content access is disabled, Safe Browsing is enabled, and web permission prompts are denied by default.

## Privacy boundaries and limitations

Luminous has no account, cloud sync, telemetry, or analytics service. Bookmarks, regular history, and preferences remain in app-local storage. Websites and the selected search provider still receive the network requests you send them.

Private tabs are omitted from local history, but they are not isolated cookie profiles: Android WebView cookie storage is process-global and is cleared when crossing private-tab boundaries. This can sign you out of websites in regular tabs. Ad and tracker protection uses a Brave-derived native filter engine with EasyList, Fanboy's Annoyance, and EasyPrivacy subscriptions, cached locally and refreshed over HTTPS when available. The list host can see the device network address during updates, but Luminous does not send it browsing URLs. The WebView-based browser still cannot offer all Brave filter behavior (including full extension/scriptlet support), so ads or trackers may remain and some sites may break. Optionally enabling Luminous DNS starts a DNS-only Android VPN, scoped to the Luminous app; it uses DNS-over-HTTPS for lookups, while normal website connections do not go through the tunnel. Android shows its VPN indicator and another VPN may conflict. The current DNS relay handles IPv4/UDP; rare TCP-fallback or oversized DNS replies may fail. The chosen resolver can observe the domain lookups it receives. This feature does not hide your IP or provide a full VPN. You can still configure Android's separate system-wide Private DNS manually. These features do not make browsing anonymous or guarantee complete privacy.

Other limitations include no custom blocklists/allowlists, export/import, offline pages, reader mode, file upload controls, in-app website permission UI, or comprehensive tablet-specific navigation.

## Build locally

Requirements: JDK 17, Android SDK platform 36 and build tools, Android NDK `27.2.12479018`, CMake `3.22.1`, and Gradle 8.13.

```sh
gradle --no-daemon clean testDebugUnitTest assembleDebug
```

The installable local APK is generated under `app/build/outputs/apk/debug/`. Generated binaries are not committed.

## License and support

See the repository for source, build workflows, and license information. The vendored Brave-derived native filter engine's upstream attribution and LGPL-2.1/MPL-2.0 notices are in [`adblock-client/`](adblock-client/). Report issues or request features via [GitHub Issues](https://github.com/1-aftab/Luminous/issues).
