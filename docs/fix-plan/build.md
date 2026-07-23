# Build & tooling

File:line references are from commit `133f95e` (2026-07-23). Verify before editing.
All items are independent and low-risk unless noted. After each: `./gradlew check`
still passes; for wearOs changes also `./gradlew :wearOs:assembleDebug`.

---

## BUILD-01 — Remove dead `kapt` plugin

`composeApp/build.gradle.kts:10` applies `kotlin("kapt")` but no `kapt(...)`
dependency exists anywhere. Adds stub-generation task overhead and is a known
configuration-cache irritant (config cache is enabled, `gradle.properties:7`).
Delete the line.

## BUILD-02 — Use catalog alias for parcelize plugin

`composeApp/build.gradle.kts:11` applies raw `id("kotlin-parcelize")` while the
catalog defines `jetbrainsKotlinParcelize` (`gradle/libs.versions.toml:112`),
which `wearOs/build.gradle.kts:5` already uses. Switch to
`alias(libs.plugins.jetbrainsKotlinParcelize)`. Also: root `build.gradle.kts`
pre-declares `androidLibrary` with no library modules — remove.

## BUILD-03 — Remove hand-pinned androidx Compose artifacts from androidMain

`composeApp/build.gradle.kts:76-77` adds `libs.compose.ui` /
`libs.compose.ui.tooling.preview` (androidx, hand-pinned 1.8.3 at
`libs.versions.toml:18`) on top of the CMP plugin's own androidx mapping
(CMP 1.8.2). Aligned by luck; any one-sided bump creates silent skew. Drop the
pins; the CMP plugin resolves Android artifacts itself. Then delete orphaned
`compose`/`material3` version entries from the catalog if unused.

Also non-standard: both `compose.material` **and** `compose.material3` in
commonMain (`composeApp/build.gradle.kts:49-50`) — doubles design-system payload.
Check which M2 usages remain and migrate to M3 only (may be a larger UI task;
if so, split it out).

## BUILD-04 — wearOs: dead composeOptions, deprecated kotlinOptions, BOM bypass

`wearOs/build.gradle.kts`:
- Lines 53-55: `composeOptions { kotlinCompilerExtensionVersion = "1.5.10" }` is
  **ignored** since the Kotlin 2.x `composeCompiler` plugin is applied (line 3);
  fossil from Kotlin 1.9. Delete the block (keep `buildFeatures.compose = true`).
- Lines 47-52: `kotlinOptions { jvmTarget = "11" }` — deprecated AGP DSL; use
  `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_11) } }`.
- Lines 66-70: `platform(libs.androidx.compose.bom)` is imported but
  `libs.compose.ui`/tooling-preview carry explicit `version.ref = "compose"`
  (`libs.versions.toml:68-70`), overriding the BOM. Either make the aliases
  version-less under the BOM or drop the BOM.
- Line 15: `targetSdk = 34` hardcoded vs catalog 36 (`libs.versions.toml:8`).
  Deliberate (commit `f73da6f`, Wear OS requirement) but invisible — add a
  `wear-targetSdk = "34"` catalog entry and reference it.

## BUILD-05 — Prune unused version-catalog entries

`gradle/libs.versions.toml` declares libraries with zero usages in any `*.kts`
(KMP wizard template residue): `androidx-core-ktx`, `androidx-testExt-junit`,
`androidx-espresso-core`, `androidx-appcompat`, `androidx-constraintlayout`,
`androidx-material`, `androidx-datastore` (only `-preferences` is used), `junit`,
`kotlin-testJunit`, `compose-material-icons-core`, `compose-foundation`,
`compose-material` (androidx one) — catalog lines ~47-52, 56-57, 71-73. Remove
them plus their now-orphaned version keys (`androidx-espresso`,
`androidx-testExt`, `androidx-constraintlayout`, …). Verify each with a grep
before deleting.

## BUILD-06 — gradle.properties cleanup

- `kotlin.native.cacheKind=none` — workaround from JetBrains' old compatibility
  doc; unnecessary on Kotlin 2.2 and slows every incremental iOS build. Remove,
  then verify an iOS framework build still links.
- Add `org.gradle.parallel=true` — free win for a 2-module build.
- `android.experimental.sdkInfraAlignment=true` — experimental flag, no comment
  why. Investigate; comment or drop.

## BUILD-07 — settings.gradle.kts cleanup

- `enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")` (line 2) — never used, no
  inter-module dependencies. Remove.
- JitPack repo added unfiltered for one dependency (requery `sqlite-android`).
  Scope it: `maven("https://jitpack.io") { content { includeGroup("com.github.requery") } }`
  so JitPack isn't probed for everything.

## BUILD-08 — CI improvements

`.github/workflows/build.yml`:
- `distribution: 'adopt'` — AdoptOpenJDK is archived; use `temurin`.
- No Gradle caching — every push is a cold build. Add `gradle/actions/setup-gradle`
  (or `setup-java` with `cache: gradle`).
- Add `actions/wrapper-validation`; replace `chmod +x ./gradlew` with a committed
  exec bit (`git update-index --chmod=+x gradlew`).
- **iOS is never compiled in CI** (ubuntu runner runs only `check`), so `iosMain`
  breakage ships silently. Add a macOS job running at least
  `:composeApp:compileKotlinIosArm64` (or `linkDebugFrameworkIosArm64`) — if not
  on every push (macOS minutes cost), then on release branches/tags.
- `composeApp/src/androidInstrumentedTest` (3 files, screen parcelization) is
  never executed in CI either — note or wire an emulator job if desired.

## BUILD-09 — iOS floor: embrace iOS 18 [DECIDED 2026-07-23]

Contradiction: Xcode sets `IPHONEOS_DEPLOYMENT_TARGET = 18.2`
(`iosApp/iosApp.xcodeproj/project.pbxproj:253` and siblings), but the SQLDelight
dialect is pinned to `sqlite-3-30-dialect` (`gradle/libs.versions.toml:81`) for
"iOS 14.1 / SQLite 3.32.3" per CLAUDE.md — and BUG-09 shows the code already
violates that floor anyway (`unixepoch()`).

**Decision (owner, 2026-07-23): embrace the iOS 18 floor.** Bump dialect to
`sqlite-3-38-dialect`, keep deployment target 18.2, update the CLAUDE.md SQLite
note and the comment at `drinks/DrinkOperations.kt:63-66`. Resolves BUG-09 by
making `unixepoch()` legal — no SQL changes needed. Execute as part of BUILD-13
(dialect availability may depend on SQLDelight version).

## BUILD-10 — Upgrade SQLDelight to 2.1.x; remove stately workaround

`libs.versions.toml:94-96` + `composeApp/build.gradle.kts:92` add a manual
`stately-common` dependency — a known workaround for SQLDelight 2.0.x on iOS.
SQLDelight is at 2.0.2 (`libs.versions.toml:28`); upgrading to 2.1.x removes the
need. Concrete structural payoff of the version bump beyond hygiene. After
upgrade: delete the stately entries, run `./gradlew check` and
`verifySqlDelightMigration`, build the iOS framework.

## BUILD-11 — Sync iOS version numbers from the version catalog

App version lives in `libs.versions.toml:2-3` (`app-version-code`,
`app-version-name`), but iOS ships `MARKETING_VERSION = 1.2.6` hand-copied in
`iosApp/Configuration/Config.xcconfig`, and `CURRENT_PROJECT_VERSION` is frozen
at 1 (never tracks `app-version-code`). Options: a small Gradle task generating a
`Generated.xcconfig` from the catalog, or at minimum a release-checklist note in
the docs. Android versionCode derivation reminder: `composeApp` = `code * 10`,
`wearOs` = `code * 10 + 1`.

## BUILD-12 — Delete leftover default-project files

- `composeApp/build.gradle.kts:104`:
  `sourceSets["main"].resources.srcDirs("src/commonMain/resources")` points at a
  directory that does not exist (resources live in `commonMain/composeResources`,
  handled by the CMP plugin). The "it is actually needed" comment is stale.
  Delete the line; verify resources still load on both platforms.
- `composeApp/src/main/` contains only empty default `res/drawable` directories —
  delete the whole tree.

## BUILD-13 — Upgrade Kotlin / Compose Multiplatform / AGP / dependencies to latest

**Effort:** Large. **Do after:** TEST-00 + pinning tests exist (safety net),
and after BUILD-01/03/04/05/06/07 (dead or hand-pinned config either breaks or
confuses new tooling; smaller catalog = readable upgrade diff). **Includes:**
the BUILD-09 floor decision and BUILD-10 (SQLDelight 2.1.x).

**DONE 2026-07-23** (stages committed separately on `fix-plan-work`). Landed:
Kotlin 2.4.10, CMP 1.11.1 (iosX64 target dropped — CMP no longer publishes
Intel-simulator artifacts), AGP 8.13.2, SQLDelight 2.3.2 + sqlite-3-38
dialect, Koin 4.2.2, kotlinx-datetime 0.8.0, coroutines 1.11.0, koalaplot
0.11.2 (API breaks ported in graphs/), full Wear stack at wear-compose 1.6.2.

Deliberately NOT taken, follow-ups for a future item:
- **AGP 9.x + Gradle 9.x** — breaking major; wrapper stays 8.13 (AGP 8.13's
  floor). KGP now warns Gradle 8.13 is deprecated, so this moves up in
  priority. IMPORTANT: on AGP 9 the single-module layout (KMP androidTarget +
  com.android.application in one module) is on the way out — the current KMP
  template splits into a shared module using the new
  com.android.kotlin.multiplatform.library plugin plus a thin androidApp.
  Owner's reference project at ../LatestKmpTest (Gradle 9.1 + AGP 9.0.1) shows
  the target shape, incl. the new withHostTest/withDeviceTestBuilder test DSL.
- **androidx lifecycle 2.11** — requires compileSdk 37, above AGP 8.13's
  ceiling; pinned to 2.10.0. Revisit with the AGP 9 move.
- **Voyager** — stays 1.0.1 (works under Kotlin 2.4 incl. K/N native cache);
  new upstream line uses a `<kotlin>-<cmp>` versioning scheme. Superseded by
  ARCH-01 direction anyway.
- Deprecation warnings to clean up: koalaplot LinePlot2/AreaPlot2/
  HorizontalLine (graphs/, screens/today/DailyBacGraph.kt), M3
  rememberSwipeToDismissBoxState confirmValueChange
  (ui/composables/SwipeControl.kt), CMP `runtime: String` accessor in
  composeApp/build.gradle.kts.

Approach:
- Bump in stages, `./gradlew check` + Android install + iOS framework build
  between stages: (1) AGP/androidx, (2) Kotlin + CMP together, (3) SQLDelight
  → 2.1.x (then remove `stately-common`, BUILD-10), (4) the rest (Koin,
  kotlinx-datetime — watch for its API breaks around `Instant`/`Clock` moving
  to stdlib, coroutines, play-services-wearable, Wear Compose).
- Voyager: stay on latest 1.x during this item. Migration off Voyager (if
  ever) belongs to ARCH-01, not the version bump.
- kapt/parcelize/compose-compiler plugin versions ride the Kotlin version.
- iOS: after the bump, verify `iosApp` builds in Xcode and the framework links
  (`kotlin.native.cacheKind=none` removal from BUILD-06 interacts here).
- Wear: `wearOs` compiles against new AGP/Kotlin; keep `targetSdk = 34`
  (BUILD-04 note) unless Wear OS requirements changed.
- Update CLAUDE.md and this file's baseline note afterwards.

**Verify:** `./gradlew check` + `verifySqlDelightMigration` green; app runs on
Android emulator; iOS app builds and launches in simulator; wear app installs;
pinning tests unchanged and green.

---

## Note on source layout (no action, documented decision)

Kotlin sources under `composeApp/src/*/kotlin/` omit the `fi/tuska/beerclock`
package prefix while the SQLDelight tree uses the full path — two conventions in
one module, and IDE package-mismatch inspections fight it. Restructuring is a big
mechanical churn for modest gain; CLAUDE.md documents the quirk. Revisit only if
a large refactor touches most files anyway.

Likewise `namespace`/`applicationId` `fi.tuska.beerclock` shared by both modules
is intentional (Wear companion must share the package name) — generated
`R`/`BuildConfig` would collide if the modules ever shared a classpath; worth a
comment in both build files, nothing more.
