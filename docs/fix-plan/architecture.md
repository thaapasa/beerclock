# Architecture refactors

File:line references are from commit `133f95e` (2026-07-23). Verify before editing.
These are larger, design-level changes. Each is independently shippable unless a
dependency is noted.

---

## ARCH-01 — Adopt a retained ViewModel story

**Effort:** Large. **Depends on:** BUG-03 first (small hardening pays off
immediately even if this lands later).

**Problem:** Custom `ViewModel` (`composeApp/src/commonMain/kotlin/ui/composables/ViewModel.kt:10`)
is retained via `rememberWithDispose` (`ui/composables/Disposable.kt:13`), so VM
lifetime == composition lifetime:
- Voyager removes screens from composition on push; the bottom bar uses
  `navigator.replaceAll` (`ui/layout/MainLayout.kt:45-47`) — every tab switch,
  push, and (Android) configuration change destroys all VM state and reloads from
  DB.
- Screens are `@CommonParcelize` (`screens/ParcelableScreen.kt:6`) so the nav stack
  survives process death, but VM state never survives anything.
- Symptom/workaround already in the code: `HistoryScreen` smuggles gauge values
  through screen constructor params (`screens/history/HistoryScreen.kt:38-39`,
  `screens/history/HistoryViewModel.kt:38-40`).

**Status 2026-07-25: DONE — phase 2 delivered.** Voyager is gone. Navigation
3 (multiplatform 1.1.1, wizard-baseline versions) provides the back stack:
`@Serializable` NavKey destinations with an explicit polymorphic serializers
module (`screens/Destinations.kt`, pinned by `DestinationSerializationTest`),
owned back-stack management in `screens/AppNavigator.kt` (tab switch = reset
to root, the old replaceAll semantics). ViewModels are androidx ViewModels in
per-destination stores (editor screens now survive rotation); tab-root VMs
are keyed in the Activity-level store (`rememberTabRootViewModel`), same
lifetimes the bridge provided. The custom ViewModel base, Disposable/
rememberWithDispose, ScreenViewModelStores, ParcelableScreen, and the whole
CommonParcelize machinery in `shared` are deleted. ViewModels take navigation
callbacks per call — never at construction — because they outlive the
composition that created them.

**Status 2026-07-23 (historical): retention DELIVERED via a small bridge;
library migration re-decided as Navigation 3.** Investigation during implementation: Voyager
1.0.1 has no multiplatform per-screen ViewModelStoreOwner, and CMP's
`viewModel()` scopes to the Activity, so adopting androidx ViewModels without
per-screen stores would gain nothing. Meanwhile Navigation 2 multiplatform is
already superseded — Navigation 3 gained CMP support in 1.10 (Jan 2026).

**New plan (owner-approved):**
1. DONE: `ui/composables/ScreenViewModelStore.kt` — ~100-line bridge retaining
   ViewModels per Voyager screen key. Tab roots (Home/History/Statistics) are
   permanent (replaceAll removes them from the stack on every switch); other
   retained screens dispose when they leave the stack; MainActivity clears all
   on real exit. Tab-root VMs survive tab switches and rotation. (The
   original navigator-as-var shim for retained VMs was removed by ARCH-08b:
   VMs no longer hold a navigator at all.)
2. LATER (own project, when Navigation 3 multiplatform has matured — needs
   polymorphic serialization for destination keys on iOS, and the
   VM-scoping/decorator artifacts to stabilize): migrate Voyager → Navigation 3,
   adopt androidx ViewModels via its per-destination stores, delete the bridge.
   Natural companion to the AGP 9 module restructure. Editor screens keep
   composition-scoped VMs until then (rotation loses editor input state —
   same as before the bridge, no regression).

**Original decision (superseded): multiplatform androidx `lifecycle-viewmodel`.**
Already a declared dependency (`composeApp/build.gradle.kts:54`) but unused.
`viewModelScope` (SupervisorJob + Main.immediate) fixes BUG-03 by construction.
Aligns with an eventual move from maintenance-mode Voyager to JetBrains
androidx-navigation — that migration is a separate, optional follow-up, not part
of this item; Voyager stays for navigation itself.

Implementation notes:
- Migrate custom `ViewModel` base to extend `androidx.lifecycle.ViewModel`;
  replace VM `launch` on the custom scope with `viewModelScope.launch`;
  `onDispose` becomes `onCleared`.
- Retention scoping with Voyager still in place: instantiate via a
  ViewModelStoreOwner tied to the screen (or keep `rememberWithDispose` as an
  interim retention shim per screen until navigation migration) — resolve the
  exact wiring when executing, post-upgrade (BUILD-13 first; library versions
  affect the available APIs).
- `rememberWithDispose` stays for non-VM disposables.
- Rejected alternative (for the record): Voyager `ScreenModel` — smaller delta
  but deepens coupling to a maintenance-mode library.

The HistoryScreen constructor-param hack (gauge values smuggled through screen
params) gets removed as part of this item.

**Verify:** Switch tabs / rotate device — screen state (scroll position, loaded
lists, gauges) survives without a DB reload.

---

## ARCH-02 — Replace EventBus consume/replay choreography with app-level snackbar host

**Effort:** Medium.

**Problem:** `events/EventBus.kt:14` uses `MutableSharedFlow(replay = 5)` and
`events/Event.kt:6-13` adds a mutable `isConsumed` flag. The replay cache is
load-bearing: `screens/drinks/create/NewDrinkViewModel.kt:26-34` posts
`DrinkRecordAddedEvent` then pops the screen; the destination's
`DrinkObservingViewModel` doesn't exist yet and relies on replay to show the
"drink added" snackbar; `screens/newdrink/NewDrinkViewModel.kt:61` must pass
`consumeEvent = false` to avoid stealing the event. Issues:
- Which observer consumes an event is dispatch-order-dependent, not "topmost
  screen". Each `DrinkObservingViewModel` owns a private `SnackbarHostState`
  (`screens/today/HomeViewModel.kt:37`, `screens/history/HistoryViewModel.kt:43`),
  so a snackbar can be shown on a host that isn't on screen.
- `isConsumed` is a plain `var` mutated from collector coroutines with no
  synchronization — safe only because all collectors happen to run on Main
  (`EventBus.kt:27-42` filter-then-consume is non-atomic).
- Replay pins the last 5 events (and their `DrinkRecordInfo` payloads) forever.

**Fix:** One `SnackbarHostState` owned at `MainLayout`/App level; screens/VMs
request snackbars through it (or a small `MessageService` singleton). Then events
no longer need `isConsumed` or replay: `Event` becomes a plain sealed interface,
`EventBus` a `MutableSharedFlow(replay = 0, extraBufferCapacity = n)` used only
for genuine data-changed notifications.

**Verify:** Add drink from New Drink screen → snackbar appears on the screen you
land on; no duplicate snackbars with multiple observing screens alive.

---

## ARCH-03 — Replace hand-rolled Query flows with SQLDelight coroutines-extensions

**Effort:** Small. **Subsumes:** BUG-05. **Related:** BUG-03.

**Problem:** `drinks/DrinkOperations.kt:79-103` reimplements
`app.cash.sqldelight:coroutines-extensions` with defects (see BUG-05 for the full
list: listener-thread queries, throwing `executeAsOne`, ignored `trySend`,
missing `flowOn(IO)` at several call sites).

**Fix:**
- Add `app.cash.sqldelight:coroutines-extensions` to commonMain.
- Replace `asFlow().map { executeAsList }` with
  `query.asFlow().mapToList(Dispatchers.IO)`.
- Replace `asRowFlow` with `mapToOneOrNull(Dispatchers.IO)` and handle the null
  row (fixes the disappearing-aggregate crash in `DrinkService.flowDrinkDetails`,
  `drinks/DrinkService.kt:105-117`).
- Audit call sites: `flowUnitsForWeek` (`DrinkService.kt:77-84`), `flowDrinkNotes`
  (`DrinkService.kt:119-133`), collectors in
  `screens/history/HistoryViewModel.kt:61-65` and
  `screens/library/DrinkLibraryViewModel.kt:114,122`.
- Delete `DrinkOperations.kt:79-103`.

**Verify:** `./gradlew check`; exercise Today/History/Library screens; delete all
drinks of an aggregate while its detail flow is collected → no crash.

---

## ARCH-04 — Move service construction into Koin; constructor-inject

**Effort:** Medium. **Pairs well with:** ARCH-05.

**Status: DONE 2026-07-25.** Services (`DrinkService`, `DrinkTimeService`,
`MixedDrinksService`, `UserStore`, `WearSyncService`, `SnackbarService`,
`DrinkEventNotifier`) are registered as singles in `commonModule()` with
constructor injection; one application `CoroutineScope` (SupervisorJob +
Main + logging exception handler) is provided by Koin and injected into
snackbar/notifier/wear-sync work. Consumers take dependencies as constructor
parameters defaulting to `di/koinGet()` (global-Koin resolve), so ViewModels
created in composables get the shared singletons while tests can pass
substitutes without a Koin swap. The DrinkService↔WearSyncService cycle is
broken with a `Lazy` on the sync side; `WearSyncService.triggerSync()` is now
an instance method. `KoinComponent` remains only at true entry points
(`Strings` companion, `Theme`) and in the ARCH-05 value objects
(`BasicDrinkInfo`, `MixedDrink*`, `BacStatus`, `BacGraphData`,
`StatisticsData`), which are that item's scope.

**Problem:** Koin is used as a pure service locator. `commonModule()`
(`di/Koin.kt:24-39`) registers only ~5 things; everything else is `new`-ed ad hoc
and reaches into Koin via `KoinComponent` + field `get()`:
`drinks/DrinkService.kt:26-30`, `settings/UserStore.kt:16-18`,
`localization/Strings.kt:32` (static injection via companion). Each VM constructs
its own `DrinkService`; each `DrinkService` constructs its own `WearSyncService`
(`DrinkService.kt:30`). Consequences: nothing is substitutable in tests without a
global Koin swap; the object graph is invisible.

**Fix:** Register `DrinkService`, `DrinkTimeService`, `UserStore`,
`WearSyncService`, `EventObserver` (etc.) as `single`/`factory` in `commonModule()`
with constructor injection; VMs receive them via constructor (Koin `get()` at the
single composition-root point, or parameters from the screen). Reserve
`KoinComponent` for true entry points.

Also fold in: three services now build identical ad-hoc app-lifetime scopes
(`CoroutineScope(SupervisorJob() + Dispatchers.X)`) — `ui/composables/SnackbarService.kt`,
`events/DrinkEventNotifier.kt`, and the `wear/WearSyncService.kt` companion.
Provide one application `CoroutineScope` from Koin and inject it, so app-lifetime
work has a single owner.

**Verify:** `./gradlew check`; grep shows `KoinComponent` only at entry points.

---

## ARCH-05 — Decouple domain value objects from Koin/GlobalUserPreferences

**Effort:** Medium. **Unblocks:** TEST-01/02/03, BUG-07, BUG-08 testing.

**Status: DONE 2026-07-25** (calculators were done earlier with TEST-01).
- `BasicDrinkInfo`, `MixedDrink`, `MixedDrinkItem` are plain value classes;
  `units()`/`burnOffTime()`/`totalUnits` take `UserPreferences` as a
  parameter. Composables read prefs via `settings/currentUserPrefs()`
  (reactive, reads the global Compose state).
- `MixedDrinkInfo`/`MixedDrinkItem` default keys are content-derived (no
  more `Clock.System.now()` identity); DB rows keep `"$id-$version"`.
- Layering fixed: `util/TimeInterval` is a pure value type; drinking-day
  interval construction (`intervalOfDays/Year/Month/Week`) and
  `lengthInDays` moved into `DrinkTimeService`.
- `StatisticsByCategory` no longer builds `GaugeValue`/`AppIcon`; the gauge
  is built in `CategoryStatisticsView`. `StatisticsData` dropped
  `KoinComponent`.
- `BacStatus`/`BacGraphData` take `times`/`prefs` as constructor parameters
  (Koin-resolved defaults at the app seam; tests pass explicit values).

Left as-is, deliberately: `DrinkInfo`/`DrinkRecordInfo` still wrap + copy
`BasicDrinkInfo` fields (Parcelize wants constructor properties; memory-only
duplication); `StatisticsPeriod.range` constructs `DrinkTimeService()` with
default-injected prefs (Parcelable screen params can't carry the service);
`CategoryStatistics.title` is localized at load time (objects are
short-lived, reloaded per view).

**Problem:** Value objects are Koin components:
- `drinks/BasicDrinkInfo.kt:40-43` (and `MixedDrink`, `MixedDrinkItem`) resolve
  `GlobalUserPreferences` at construction; they are simultaneously `open class` +
  Parcelize + `KeyedObject`.
- `DrinkInfo`/`DrinkRecordInfo` both *store* the wrapped `info` and copy every
  field into the superclass constructor — double representation.
- Layering inversion: `util/TimeInterval.kt:3,32,51` instantiates
  `drinks.DrinkTimeService` (which needs Koin) from a util class;
  `DrinkTimeService` is constructed ad hoc everywhere and captures
  `TimeZone.currentSystemDefault()` per instance.
- Non-deterministic identity: `MixedDrinkInfo`/`MixedDrinkItem` default
  `key = "$id-${Clock.System.now().toDbTime()}"` (`drinks/mix/MixedDrink.kt:27,98`)
  — equal-content objects created a second apart compare unequal via
  `KeyedObject.equals` (`database/KeyedObject.kt:9-11`), defeating Compose skipping.
- `StatisticsByCategory` (`drinks/Statistics.kt:49-68`) mixes domain aggregation
  with UI concerns (`GaugeValue`, `AppIcon`, localized strings).

**Fix:** Make drink value objects plain data classes; computations that need prefs
take them as a parameter (e.g. `units(prefs)`); pass `TimeZone`/clock into
`DrinkTimeService` explicitly. Derive `key` deterministically from content/id.
Split UI presentation out of `Statistics`.

**Verify:** BAC/domain classes instantiable in a plain unit test without starting
Koin — this is the gate for TEST-01/02/03.

---

## ARCH-06 — Merge three BAC calculators into one with pluggable absorption model

**Effort:** Medium. **Do after:** TEST-01 exists (tests as safety net).

**Status 2026-07-23: risk mitigated, merge deferred.** The original concern was
silent divergence between the three calculators. That is now pinned by tests:
AlcoholRemainingTest asserts end-state equality with InstantBacCalculator, and
AbsorbEstimatingBacCalculatorTest asserts identical burn-off rates. All three
also share the ARCH-05 parameter-injection style. The structural merge is
still available as a cleanliness win, but the correctness risk it addressed is
covered; do it opportunistically, not as scheduled work.

**DONE 2026-07-25:** merged into one `bac/BacCalculator` engine parameterized
by `AbsorptionModel` (`InstantAbsorption` / `EstimatedAbsorption`); the three
old names remain as thin factory objects (`operator invoke` + `calculate` /
`forDrinks`), so call sites and the pinning tests were unchanged.
`AlcoholRemaining` is the same engine with `recordEvents = false`. The
duplicated burn-off derivation is gone (single `prefs.alcoholBurnOffRate` —
identical by definition to the recomputed variant). Old three files deleted.

**Problem:** `bac/` contains three near-identical calculators:
`AlcoholRemaining` is `InstantBacCalculator` minus event recording;
`AbsorbEstimatingBacCalculator` differs only in the absorption schedule. They have
already diverged: `AlcoholRemaining` uses `prefs.alcoholBurnOffRate` while
`AbsorbEstimating` recomputes it from `volumeOfDistribution`.

**Fix:** One calculator parameterized by an absorption model (instant =
zero-duration schedule). Removes ~2 files and makes divergence structurally
impossible.

**Verify:** TEST-01 suite passes unchanged; BAC graph identical before/after on a
sample day (compare series values).

---

## ARCH-07 — Stop caching `Strings.get()` in ViewModel fields

**Effort:** Small.

**Problem:** `Strings.get()` is locale-reactive only inside composition (reads
`prefs.prefs` Compose state via the companion, `localization/Strings.kt:34-47`),
but several classes cache it at construction: `screens/today/HomeViewModel.kt:41`,
`screens/history/HistoryViewModel.kt:50`,
`screens/newdrink/NewDrinkViewModel.kt:67`, `bac/BacGraphData.kt:32`. After a
language change these show stale-language text until the VM is recreated.

**Fix:** Resolve strings at call/composition time (property getter or function
call), not in a `val` initialized at construction.

**Verify:** Switch language in Settings → Home/History/graph labels update without
navigating away.

**Note:** The hand-rolled `Strings` interface itself (interface + `EnStrings` /
`FiStrings`) was judged *defensible* — compile-time exhaustiveness and typed
formatters beat resource files here. Keep it; new text still goes to the interface
and both language objects (per CLAUDE.md).

---

## ARCH-08 — Housekeeping (small independent items)

Each is trivial-to-small; safe for any session to pick up individually.

- **ARCH-08a** `ThemeViewModel` (`ui/theme/Theme.kt:95-115`) is a full ViewModel
  (scope, disposal, Koin) wrapping a pure derivation, recreated on every dark-mode
  flip via `rememberWithDispose(useDarkTheme)`. Replace with a plain composable
  function reading prefs.
- **ARCH-08b** Navigator captured inside ViewModels
  (`screens/history/HistoryViewModel.kt:41,106-126`,
  `screens/newdrink/NewDrinkViewModel.kt:17`) — navigation is a UI concern; pass
  callbacks from the screen instead. Makes VMs testable, decouples from Voyager.
  **DONE 2026-07-25:** no ViewModel holds a `Navigator` anymore.
  Composition-scoped VMs take `openScreen`/`closeScreen`/`onDone` callbacks
  from their screen; the retained History/Statistics VMs expose
  screen-factory functions (`screenForDay`, `screenFor(period)`) and the
  screen composable performs the navigation — this also deleted the
  "refresh `vm.navigator` every composition" shim from ARCH-01.
- **ARCH-08c** `di/Koin.kt:27-31` registers a `single { }` whose "instance" is the
  result of executing `PRAGMA foreign_keys` — abuses `createdAtStart` as an init
  hook. Replace with an explicit startup function (or delete entirely once BUG-06
  moves the pragma into driver config).
- **ARCH-08d** Debug/PII logging: `settings/UserStore.kt:190` logs every loaded
  bool; `androidMain/.../PreferenceStore.android.kt:17-25` logs every preference
  value; `androidMain/kotlin/wear/WearSync.android.kt:35` logs full BAC status at
  info. Remove or drop to debug.
- **ARCH-08e** Dead code: `getCurrentThreadName()` expect + both actuals
  (`commonMain/kotlin/util/Threads.kt:3`, `androidMain`, `iosMain`) — zero call
  sites. Delete.
- **ARCH-08f** Import/export double gating: both `is...Supported()` booleans
  (`screens/settings/DataImportSettings.kt:28,54`) *and* expect/actual composable
  buttons with empty iOS bodies
  (`commonMain/kotlin/backup/ImportExportData.kt:10-20`,
  `iosMain/kotlin/backup/ImportExportData.ios.kt:13-29`,
  `ImportJAlcoMeter.ios.kt:12-18`). Keep the booleans, move Android button
  implementations behind the existing `if`, delete the iOS no-op composables.
  (Empty-body composables are a hidden failure mode if a gate check is forgotten.)
- **ARCH-08g** Context acquisition in androidMain uses three patterns:
  `KoinJavaComponent.inject(Context::class.java)` in free actual functions
  (`WearSync.android.kt:16`, `Links.android.kt:13`, `AppVersion.android.kt:12`),
  Koin constructor injection, and `LocalContext.current` passed into VMs
  (`ImportExportData.android.kt:24-25`). Consolidate on one (platform service in
  `platformModule()`); remove `KoinJavaComponent` usage; prefer
  `applicationContext` where captured.
- **ARCH-08h** `SettingsViewModel.trackChanges`
  (`screens/settings/SettingsViewModel.kt:59-72`): 11 `LaunchedEffect`s that all
  fire on first composition, calling every save — harmless only due to equality
  guards in `UserStore.setX`. Replace with `snapshotFlow` + `drop(1)` or explicit
  onChange callbacks.
- **ARCH-08i** `AppDataViewModel.getHomeScreen()` (`App.kt:43-46`) evaluates the
  disclosure flag once at startup, non-reactive — works only because
  `DisclosureScreen` navigates away itself. Fine to leave; document or make
  reactive if touched. **DONE 2026-07-25:** documented at the function.
- **ARCH-08j** File/class naming: `ImportJAlcoMeterViewModel.kt` contains
  `ImportJAlkaMetriViewModel`; button is `ImportJAlkaMetriDataButton` while
  everything else says "JAlcoMeter". Pick one spelling.
- **ARCH-08k** `iosMain/kotlin/di/Koin.ios.kt:11` doc comment says "Define
  Android-specific dependencies" (copy-paste). Also note for newcomers:
  `KoinKt.doInitKoin()` called from `iosApp/iosApp/iOSApp.swift:7` is the ObjC
  export name of `initKoin()` (`di/Koin.kt:21-22`) — renamed due to overload;
  grep for `doInitKoin` finds nothing in Kotlin. Add a comment on the Swift side
  or `@ObjCName` on the Kotlin side.
- **ARCH-08l** iOS deprecated APIs: `iosMain/.../Dialog.ios.kt:12` uses
  `UIApplication.keyWindow` (zero padding when nil on multi-scene);
  `Links.ios.kt:12` uses deprecated `openURL:` and ignores the failure result
  (Android path logs failures). **DONE 2026-07-25:** both were dead code and
  are deleted instead of modernized — links open via Compose
  `LinkAnnotation.Url` (platform UriHandler), and
  `getFullscreenDialogSafeAreaPadding` had no callers.
