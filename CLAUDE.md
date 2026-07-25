# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

Kaljakello (Beer Clock) — a Compose Multiplatform (Android + iOS) app for tracking
blood alcohol concentration (BAC) from recorded drinks, plus a separate Wear OS
companion app. Package root is `fi.tuska.beerclock`.

Modules:

- `shared` — the Kotlin Multiplatform library holding all app code (Android via
  `com.android.kotlin.multiplatform.library`, namespace
  `fi.tuska.beerclock.shared`; iOS targets `iosArm64`/`iosSimulatorArm64` build a
  static framework named `ComposeApp`). Also hosts `shared/wear-api/`, the
  phone<->watch data contract compiled into both `shared` androidMain and
  `wearOs` via srcDir sharing.
- `androidApp` — thin Android application shell (`com.android.application`,
  namespace/applicationId `fi.tuska.beerclock`): MainActivity, Application class,
  manifest, launcher resources, instrumented tests
- `wearOs` — Android-only Wear OS companion app (plain Jetpack Compose, not KMP)
- `iosApp` — Xcode project wrapping the shared framework; entry point is
  `iosApp/iosApp/iOSApp.swift`, which calls `KoinKt.doInitKoin()`

## Commands

```bash
./gradlew check                        # run all tests + verifications (what CI runs)
./gradlew verifySqlDelightMigration    # verify .sqm migrations match .sq schema
./gradlew :androidApp:installDebug     # install Android app on emulator/device
./gradlew :shared:testAndroidHostTest --tests 'fi.tuska.beerclock.util.NumbersTest'  # single test class
```

Common-code tests live in `shared/src/commonTest` and run on the Android/JVM
target via the test tasks above. iOS app is built/run through Xcode
(`iosApp/iosApp.xcodeproj`).

CI (GitHub Actions, `.github/workflows/build.yml`) runs `./gradlew check` on every push
with JDK 17.

## Source layout quirk

Kotlin sources under `shared/src/*/kotlin/` do **not** include the
`fi/tuska/beerclock` directory prefix — e.g. package `fi.tuska.beerclock.bac` lives in
`shared/src/commonMain/kotlin/bac/`. Keep new files consistent with this.

## Architecture

- **DI: Koin.** `di/Koin.kt` defines `commonModule()` plus `expect fun platformModule()`
  with actuals in `androidMain`/`iosMain`. Services are resolved via `KoinComponent`.
  The expect/actual pattern is used throughout for platform code (`util/`, `logging/`,
  `backup/`, `wear/`, dialogs, theme).
- **Database: SQLDelight.** Schema `.sq` files in
  `shared/src/commonMain/sqldelight/fi/tuska/beerclock/database/`, migrations in
  `../migrations/*.sqm` (migration verification is enabled; schema snapshots in
  `../databases/`). Android uses the requery SQLite backend; iOS uses the
  platform-provided SQLite. The app floor is iOS 18 (Xcode deployment target
  18.2), so SQL may assume SQLite 3.38+; the dialect is pinned accordingly in
  `libs.versions.toml` (`sqldelight-dialect`). Foreign key enforcement is enabled
  in the platform driver configs (`di/Koin.android.kt` connection callback,
  `di/Koin.ios.kt` onConfiguration).
- **Navigation: Voyager (interim — planned move to Navigation 3).** Screens live
  in `screens/<feature>/`, typically a `*Screen` + `*ViewModel` pair. ViewModels
  are custom (`ui/composables/ViewModel`), not androidx ViewModels. Tab-root
  screens retain their ViewModels across tab switches and configuration changes
  via `ui/composables/ScreenViewModelStore` (`rememberScreenViewModel`); other
  screens use composition-scoped `rememberWithDispose`. The intent is to replace
  Voyager and the retention bridge with androidx Navigation 3 (multiplatform
  support landed in Compose Multiplatform 1.10) once it has matured — see
  ARCH-01 in `docs/fix-plan/architecture.md`. Don't deepen Voyager coupling in
  new code.
- **Localization: hand-rolled, not resource files.** `localization/Strings.kt` is an
  interface with `EnStrings` and `FiStrings` implementations. New user-visible text
  must be added to the interface and both language objects.
- **BAC math** is in `bac/` (calculators, formulas, graph data), drink domain logic in
  `drinks/`, cross-component messaging via `events/EventBus`.
- **Wear sync:** common `expect` API in `wear/`; Android actual uses
  `play-services-wearable` to sync state to the `wearOs` app.
- **Parcelize:** use the `fi.tuska.beerclock.util.CommonParcelize` annotation (wired via
  compiler plugin config) instead of `@Parcelize` in common code.

## Platform priorities

Development is Android-first. The watch companion exists only for Wear OS (no Apple
Watch), and not all features are supported on iOS — but basic functionality must keep
working there. When adding features, full Android support is expected; an iOS actual
may be a no-op or reduced implementation where platform support is missing.

## Privacy principles

All app data is personal and stays on the device. Do not add analytics, ads,
tracking, or any other network communication. The only exception is device backups
to the user's Google Account. Manual data export/import is user-initiated, and the
user manages the exported files themselves — the app never uploads them anywhere.

## Versioning / releases

App version name and code live in `gradle/libs.versions.toml`
(`app-version-code`, `app-version-name`). Final Android versionCodes are derived:
`androidApp` uses `code * 10`, `wearOs` uses `code * 10 + 1`. The iOS project
reads its versions from `iosApp/Configuration/Config.xcconfig`; run
`./gradlew :shared:syncIosVersions` after bumping the catalog to keep them
in sync.

## Docs

- `diary/` — project setup notes; `diary/Troubleshooting.md` has workarounds for common
  Compose Multiplatform/Gradle build errors (JDK mismatch, cleaning, etc.)
- When updating Compose Multiplatform/Kotlin versions, check the compatibility notes
  linked in `README.md`.
