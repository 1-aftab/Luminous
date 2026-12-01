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
- On-device EasyList and EasyPrivacy network filtering, supported cosmetic CSS rules, local caching, and daily HTTPS refresh when available; Android WebView limitations mean it is not feature-equivalent to Brave.
- TLS certificate errors are cancelled, mixed content is blocked, file/content access is disabled, Safe Browsing is enabled, and web permission prompts are denied by default.
- Settings lists five Android Private DNS-over-TLS providers and helps users copy a provider hostname and open Android's system settings; the selection is not applied automatically. No VPN tunnel is bundled or claimed.

## Privacy boundaries and limitations

Luminous has no account, cloud sync, telemetry, or analytics service. Bookmarks, regular history, and preferences remain in app-local storage. Websites and the selected search provider still receive the network requests you send them.

Private tabs are omitted from local history, but they are not isolated cookie profiles: Android WebView cookie storage is process-global and is cleared when crossing private-tab boundaries. This can sign you out of websites in regular tabs. Ad and tracker protection uses EasyList and EasyPrivacy network filters plus supported cosmetic CSS rules. Lists are cached locally and refreshed over HTTPS when available; the list host can see the device network address during updates, but Luminous does not send it browsing URLs. Android WebView cannot implement every filter-list feature, so coverage is not equivalent to Brave and may miss ads or break some sites. DNS choices in Settings configure Android's system-wide Private DNS manually; choosing a provider in Luminous alone does not change device DNS. DNS may help only when a restriction is DNS-based. A VPN provider, tunnel, and servers are not included. These features do not make browsing anonymous or guarantee complete privacy.

Other limitations include no custom blocklists/allowlists, export/import, offline pages, reader mode, file upload controls, in-app website permission UI, or comprehensive tablet-specific navigation.

## Build locally

Requirements: JDK 17, Android SDK platform 36 and build tools, and Gradle 8.13.

```sh
gradle --no-daemon clean testDebugUnitTest assembleDebug
```

The installable local APK is generated under `app/build/outputs/apk/debug/`. Generated binaries are not committed.

## License and support

See the repository for source, build workflows, and license information. Report issues or request features via [GitHub Issues](https://github.com/1-aftab/Luminous/issues).
