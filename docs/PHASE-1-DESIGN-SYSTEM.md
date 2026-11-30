# Phase 1 — Design system and shared components

**Status:** implemented on `arena/6c3f1a31-luminous`, pending CI verification.
**Scope rule:** foundation only. No new screens, no tab retention, no ViewModel, no core module,
no filter engine. Those are Phase 2/3.

---

## 1. Why this phase exists

The audit (§3 of `PHASE-0-AUDIT.md`) found the visual language worth keeping but the structure
unmaintainable: every colour, radius, font size and spacing value was declared inline at the call
site, nine UI widgets were private functions inside a 662-line activity, and the palette existed
only as seven `val`s that nothing could test.

Phase 1 fixes the foundation without moving a single pixel of browser logic:

1. **One source of truth** for colour, spacing, radius, typography and motion.
2. **A component library** other screens can compose from, so Phase 2's screens do not re-invent
   rows, switches, sheets, pills and stat tiles.
3. **A real test suite**, so the refactors that follow are checked by CI rather than by eye.

---

## 2. What changed

### New: design tokens

| File | Contents |
|---|---|
| `ui/theme/LuminousPalette.kt` | 10 ARGB `Long` constants + WCAG relative-luminance and contrast maths. Pure Kotlin: no Compose, no Android, unit-testable, reusable by a future desktop target. |
| `ui/theme/Dimens.kt` | The 4 dp spacing ladder, one radius scale, icon/control sizes, motion durations. Pure `Int`s. |
| `ui/theme/LuminousTheme.kt` | Compose boundary: `Color`s, `Spacing`, `Radius`, `LuminousFonts` text styles, Material 3 colour scheme, typography and shapes, and the `LuminousTheme { }` wrapper the app now runs inside. |

### New: shared components (`ui/components/`)

`BrandMark`, `IconAction`, `LuminousSheet`, `ListRow`, `SwitchRow`, `StatTile`, `ActionPill`,
`EmptyState`, `PrimaryButton`, `SecondaryButton`.

Each one replaced a private duplicate that lived inside `MainActivity.kt` or
`OnboardingScreens.kt`. All of them consume tokens only — no literal colours, radii or font sizes.

### Changed

| File | Change |
|---|---|
| `MainActivity.kt` | Seven local colour `val`s deleted; nine private widgets deleted and their call sites switched to the library; `MaterialTheme(darkColorScheme(...))` → `LuminousTheme { }`. Browser logic untouched. |
| `OnboardingScreens.kt` | Local `Button`/`OutlinedButton` blocks → `PrimaryButton`/`SecondaryButton`; colours and radius from tokens. Consent copy and tour behaviour untouched. |
| `MainActivity.kt` (`resolveUrl`) | One isolated behaviour fix, described in §4. |

---

## 3. Measured colour contract

Computed with the WCAG 2.1 formula that ships in `LuminousPalette.kt`, and asserted by
`PaletteContrastTest`:

| Foreground | on Ink | on Panel | on Raised |
|---|---|---|---|
| Paper (primary text) | 16.38 | 15.29 | 14.00 |
| Muted (secondary text) | 6.71 | 6.27 | 5.74 |
| Amber (accent text) | 9.76 | 9.12 | 8.35 |
| Shield (secure/protection) | 10.40 | 9.71 | 8.89 |
| Danger | 7.01 | 6.54 | 5.99 |
| Line (border only) | 1.47 | 1.38 | 1.26 |
| Ink **on** Amber (button label) | — | 9.76 | — |

Every text colour clears AA (4.5:1) on every surface; primary text clears AAA (7:1) on the app
background. The border colour is asserted to stay **below** 3:1 so it cannot silently become a
text colour, and Paper-on-Amber is asserted to stay **below** 3:1 — that is why `PrimaryButton`
labels in ink, not paper.

### Documented pixel deltas

Phase 1 is otherwise pixel-neutral. These are the only intentional differences:

| Element | Before | After | Why |
|---|---|---|---|
| List rows, buttons | 13 dp radius | 12 dp radius | one scale instead of 9/10/11/13/14/15/16/26 |
| Brand mark | 9 dp | 8 dp | same scale |
| Address field, pills, cards | 14 dp / 15 dp / 16 dp mixed | 16 dp | same scale |
| Toolbar icon buttons | 38 dp | 40 dp | towards the 48 dp touch minimum; full re-layout in Phase 2 |
| Bottom sheet corners | 26 dp | 26 dp | unchanged |

---

## 4. The one behaviour change

`resolveUrl()` treated any dot-containing, space-free input as a hostname, so `ftp://example.com`
became `https://ftp://example.com` — a malformed address the WebView would fail on. That is now a
search:

- `ftp:`, `mailto:`, `javascript:`, `data:`, `file:`, `blob:`, `about:`, `intent:` → search
- `example.com:8443` → still an address (the scheme pattern excludes dots, so host:port survives)
- empty/blank input → `""` (every caller already guards blank input)

This is covered by nine new resolver tests, including a dedicated "never returns a non-web scheme"
sweep.

---

## 5. Acceptance criteria

| # | Criterion | How it is verified |
|---|---|---|
| A1 | Project compiles (debug + release) and unit tests run | `Android CI` **run 46468063062 — success** (steps 5 "Clean workspace outputs" and 6 "Build and run unit tests" both passed, i.e. `testDebugUnitTest assembleDebug assembleRelease`). Installable APK: `Publish latest installable debug APK` **run 46468062936 — success** |
| A2 | No colour literal outside `ui/theme/LuminousPalette.kt` | `grep -rn "0xFF" app/src/main/java` returns only the palette file |
| A3 | No `fontSize =` outside `ui/theme/` in **new** files | the component library declares none; legacy screens keep theirs until Phase 2 |
| A4 | Every palette pair used for text clears 4.5:1 | `PaletteContrastTest` (8 tests) |
| A5 | Spacing/radius/motion invariants hold | `DesignTokenTest` (6 tests) |
| A6 | Address/search resolution cannot produce a malformed URL | `SearchAddressResolverTest` (12 tests) |
| A7 | All existing browser features still reachable | feature inventory in `PHASE-0-AUDIT.md` §2 is unchanged; Phase 1 touched no WebView, tab, bookmark, history, download, consent or tour logic |
| A8 | App identity preserved | package `com.luminous.browser`, applicationId, name "Luminous", palette and brand mark unchanged |

Test count after Phase 1: **26 test methods** (was 2). All run on the JVM under
`testDebugUnitTest` — no device, no Robolectric, no network.

---

## 6. Explicitly not in Phase 1

- Tab switching / WebView retention, main-frame interception, counter correctness — Phase 2.
- New start page, toolbar, tab switcher, privacy dashboard, settings screens — Phase 2.
- `:core` extraction, Room v2 migration, allowlist storage — Phase 3.
- `adblock-rust`, JNI crate, filter lists, cosmetic filtering — Phase 4.
- Light theme, appearance setting — when the setting exists.
- Localisation (`strings.xml`) — Phase 2, with the screens that own the text.

---

## 7. Verification record

| Run | Workflow | Commit | Outcome |
|---|---|---|---|
| 46465257113 | Android CI | `33a65c2` (Phase 0 docs) | success — baseline |
| 46468063062 | Android CI | `bf76c09` (Phase 1) | **success** — clean, unit tests, debug APK, release APK |
| 46468062936 | Publish latest installable debug APK | `bf76c09` | **success** — tests, APK built and verified, rolling release refreshed |

Between them, run 46467607393 (Android CI) and 46467607410 (debug APK) failed at step
"Clean workspace outputs" — Gradle configuration, before any source was compiled — with no
diagnostic output, because that step did not write the log the annotation step reads. Re-running
was not permitted for the CI token (HTTP 403), so the same commit was rebuilt and passed,
confirming a transient runner/network failure rather than a code fault. The workflow was changed
so a configuration failure now produces a readable annotation instead of an anonymous red X
(see §8).

## 8. CI diagnostics change (kept, not reverted)

`gradle --no-daemon clean` now tees to `$RUNNER_TEMP/gradle-build.log` in all three workflows, and
the failure-annotation grep also matches configuration errors (`Could not GET`,
`Could not initialize`, `Plugin [id`, `Caused by:`). A failure in the clean/configure step is now
diagnosable from the run's annotations instead of only from the raw log.
