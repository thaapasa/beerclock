# Wear OS findings

File:line references are from commit `133f95e` (2026-07-23). Verify before editing.
The `wearOs` module is a plain Jetpack Compose Wear app (not KMP); phone-side wear
code is `composeApp/src/commonMain/kotlin/wear/` (expect) +
`composeApp/src/androidMain/kotlin/wear/` (actual, play-services-wearable).

---

## WEAR-01 — `DataListenerService` async work can be lost; no event filtering

**Severity:** High for wear reliability. **Effort:** Small.

**Status: FIXED 2026-07-24** (commit `8e225ff`).

**Problem:** `wearOs/src/main/kotlin/wear/datalayer/DataListenerService.kt`:
- Line 21: work launched on `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)`
  while `onDataChanged` returns immediately. A `WearableListenerService` may be
  killed right after the callback returns, so the DataStore write and complication
  update requests can be lost. The scope is also never cancelled (`onDestroy` not
  overridden).
- Lines 26-38: `event.type` is not checked — a `TYPE_DELETED` event would be
  parsed into garbage state. `dataItem.uri.path == "/current-bac"` is not checked
  either.
- Manifest (`wearOs/src/main/AndroidManifest.xml:26-31`): intent filter has
  `host="*"` with no `pathPrefix`, so the service wakes for every data item.

**Fix:** Make `onDataChanged` synchronous with `runBlocking { }` (the callback
already runs on a background thread); check `event.type == TYPE_CHANGED` and the
item path; add `android:pathPrefix="/current-bac"` to the manifest filter; delete
the leaked scope.

**Verify:** Add a drink on phone → watch updates. Kill/restart watch process
mid-sync → no lost writes.

---

## WEAR-02 — Watch never syncs on settings change or import; fresh install shows zeros

**Severity:** Medium — stale limits/gauges on watch. **Effort:** Medium.

**Status: FIXED 2026-07-24** (commit `8e225ff`).

**Problem:**
- `WearSyncService.sendStatusToWatch()` is called only from `DrinkService`
  (`composeApp/src/commonMain/kotlin/drinks/DrinkService.kt:155,170,196`).
  Changing weight/gender (changes `volumeOfDistribution`), `maxBac`,
  `maxDailyUnits`, or locale in Settings never pushes to the watch — gauges and
  complications use stale limits until the next drink add/edit/delete. Data import
  (whole-DB replace) also never syncs.
- Fresh watch install / reboot shows zeros: the wear app only reads its local
  DataStore, populated by `DataListenerService.onDataChanged`. It never queries
  existing data items (`DataClient.getDataItems`) at startup.

**Fix:** Trigger `sendStatusToWatch()` from settings saves and after import —
simplest via the existing `events/EventBus` (or directly from `UserStore` setters /
import completion). On the watch, read current data items at startup via
`DataClient.getDataItems`, or implement a phone-side listener answering a refresh
request from the watch.

**Verify:** Change max BAC on phone → watch gauge max updates without recording a
drink. Fresh-install watch app with existing phone data → shows current values.

---

## WEAR-03 — Never-invoked elvis lambda in `BeerWearViewModel`; inconsistent defaults

**Severity:** Medium but latent. **Effort:** Trivial.

**Status: FIXED 2026-07-24** (commit `f1214dc`).

**Problem:** `wearOs/src/main/kotlin/wear/presentation/BeerWearViewModel.kt:48-51`:
`lastStatus?.let { ... } ?: { ... }` — the elvis branch *constructs a lambda and
never invokes it*, so the "no status" fallback gauge reset never runs. Classic
`?: run { }` bug. Harmless today only because `flowCurrentState` always emits
defaults before use. Also inconsistent defaults: `maxValue` 1.4 at
`BeerWearViewModel.kt:23` vs 1.5 in the dead branch and in
`wearOs/src/main/kotlin/wear/datalayer/DataStore.kt:40`.

**Fix:** Replace with `?: run { ... }` (or restructure with `if`); pick one default
max value and define it once.

---

## WEAR-04 — Wear payload triple-copied; burn-off formula duplicated on watch

**Severity:** Medium — silent drift risk. **Effort:** Medium.

**Status: FIXED 2026-07-24** (commit `8e225ff`). DataMap keys/path/defaults
live in one shared contract file (`shared/wear-api`) compiled into both apps
via srcDir. The burn-off formula still exists on both sides (commonMain cannot
see Android sources); its equality is pinned by `CurrentBacStatusTest`.

**Problem:** The phone↔watch contract is hand-kept in sync in three places via
stringly-typed DataMap keys (`"locale"`, `"time"`, …):
1. commonMain `wear/WearSync.kt:10-19` (`CurrentBacStatus` data class) + key writes
   in `androidMain/kotlin/wear/WearSync.android.kt:21-28`;
2. key reads in `wearOs/.../DataListenerService.kt:28-37`;
3. a third copy of key names in `wearOs/.../DataStore.kt:19-26`.

The BAC burn-off math is also re-implemented on the watch
(`wearOs/src/main/kotlin/wear/CurrentBacStatus.kt:40,48-53`), duplicating
`bac/BacFormulas` constants — the 0.15 g/h/L factor is hardcoded there. A key typo
or formula drift fails silently.

Bonus oddity: commonMain `wear/WearSync.kt:3,11` uses
`androidx.compose.ui.text.intl.Locale` (a Compose UI text type) inside the sync
payload data class — surprising dependency direction.

**Fix:** Extract a small shared module (or at minimum one shared source file
consumed by both `composeApp` androidMain and `wearOs`) holding: DataMap key
constants, the `CurrentBacStatus` fields, and the burn-off constant/formula.
Replace the Compose `Locale` in the payload with a plain string tag.

**Verify:** Grep confirms each key literal exists in exactly one file; watch BAC
countdown matches phone for the same status.

---

## WEAR-05 — Localized context discarded — complication strings follow system locale

**Severity:** Low. **Effort:** Small.

**Status: FIXED 2026-07-24** (commit `8e225ff`).

**Problem:** `wearOs/.../RangedComplicationService.kt:50-52` —
`LocaleHelper.setCurrentLocale` returns a localized `Context` that is discarded;
only the `Locale.setDefault` side effect remains, so number formatting localizes
but `getString(...)` resource selection (en/fi) still follows system configuration.
Same discarded-context issue at `DataListenerService.kt:41`.

**Fix:** Use the returned localized context for resource lookups
(`localizedContext.getString(...)`).

**Verify:** Phone app set to Finnish on an English-system watch → complication
labels in Finnish.

---

## WEAR-06 — Misc wear cleanups

**Severity:** Low. **Effort:** Trivial each.

**Status: FIXED 2026-07-24** (commit `7ab0c8e`).

- `wearOs/src/main/kotlin/WearRoot.kt:5` — `defaultTime = Instant.now().toEpochMilli()`
  frozen at class-load time, used as "missing data" default in `DataStore.kt:34,36`
  and `DataListenerService.kt:31,33`. Value differs per process start; intent
  unclear. Replace with an explicit sentinel (e.g. 0 + null handling).
- `CurrentBacComplicationService.kt:27-28` / `DailyUnitsComplicationService.kt:30-31` —
  `ComponentName(context, this::class.java.declaringClass!!)` in a companion:
  obscure reflection; `CurrentBacComplicationService::class.java` does the same.
- `wearOs/release/wearOs-release.aab` is a build artifact checked into git — delete
  and gitignore.
- Logging: `WearSync.android.kt:35` logs full BAC status at info level on every
  sync; `androidMain/.../PreferenceStore.android.kt:17-25` logs every preference
  value. Personal data in logcat — drop to debug or remove (see also ARCH-08).
