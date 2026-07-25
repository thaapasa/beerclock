# Clear bugs

File:line references are from commit `133f95e` (2026-07-23). Verify before editing.
Source layout reminder: package `fi.tuska.beerclock.bac` lives in
`composeApp/src/commonMain/kotlin/bac/` (no package dir prefix).

---

## BUG-01 — Four preferences persisted but never loaded

**Severity:** High — user-visible. **Effort:** Trivial.

**Problem:** `UserStore.load()` (`composeApp/src/commonMain/kotlin/settings/UserStore.kt:151-179`)
never reads `drivingLimitBac`, `maxBac`, `maxDailyUnits`, `maxWeeklyUnits`, although
setters persist them (`UserStore.kt:84-114`) and the preference keys exist
(`UserStore.kt:135-138`). Every app restart silently resets these to defaults
(0.5 ‰, 1.0 ‰, 7, 14). Directly affects `HomeViewModel.canDrive()`
(`screens/today/HomeViewModel.kt:75`) — a user who configured a stricter or looser
legal driving limit gets the default back after restart. Also affects gauge maxima.

**Fix:** Add the four missing reads to `load()`, mirroring the existing key reads.

**Verify:** Set each of the four values in Settings, force-stop the app, relaunch,
confirm values survive. Consider a small unit test if `UserStore` gets decoupled
from Koin (ARCH-05).

---

## BUG-02 — DB import/export copies live SQLite file under open connection

**Severity:** High — corruption risk. **Effort:** Medium.
**Status: FIXED 2026-07-23.** Chosen design differs from the sketch below: no
driver close/swap at all. Export = `VACUUM INTO` a temp snapshot (consistent
under WAL, works on the live connection), then stream to the picked Uri.
Import = copy to temp file, migrate the temp in place if it is an older
schema (open once with a schema-aware driver; newer schemas rejected via
`PRAGMA user_version` check), then `ATTACH` + delete/insert-select all data
tables inside ONE transaction on the live connection — failure or
cancellation rolls back, so the mid-operation-corruption class is gone by
construction, and the composition-scoped coroutine is now harmless. Query
listeners notified afterwards so open flows refresh. Implementation in
`composeApp/src/androidMain/kotlin/database/DataBackup.kt`; instrumented
tests (round-trip, older-version migration, newer-version rejection, rollback
on failure) in `androidInstrumentedTest/kotlin/database/DataBackupTest.kt`.
Post-review fix: the migration open must execute a statement — the driver
opens lazily, so a bare construct-and-close never ran the migrations.

**Problem (import):** `ImportDataViewModel`
(`composeApp/src/androidMain/kotlin/backup/data/ImportDataViewModel.kt:32`)
copies the picked file directly over `getDatabasePath("beerdatabase.db")`
(via `Uri.copyTo`, `backup/Utils.kt:11-16`) while the Koin-singleton
`AndroidSqliteDriver` (`androidMain/kotlin/di/Koin.android.kt:15-22`) holds the
file open. Issues:
- No connection close/reopen; cached statements reference the old file. Undefined
  behavior / corruption risk.
- `-wal` / `-shm` sibling files are not handled; a hot journal from the old DB can
  be replayed over the new file.
- SQLDelight query listeners are not notified — UI shows stale data until process
  restart.
- `verifyBackupFile` only counts rows; no `PRAGMA user_version` check, so a backup
  from a newer app version installs a future-schema DB → downgrade crash on next open.
- The import coroutine runs in the ViewModel scope
  (`backup/data/ImportExportViewModel.kt` via the `launch` helper in
  `ui/composables/ViewModels.kt`), which is cancelled when the Settings
  destination leaves the back stack; navigating away mid-copy cancels the
  copy halfway through the live DB file.

**Problem (export):** `ExportDataViewModel.kt:34` copies the live file with no WAL
checkpoint or lock — torn/stale copy if a write is in flight.

**Fix sketch:**
- Import: copy to a temp file first; validate row counts *and*
  `PRAGMA user_version <= current schema version` on the temp file; close the
  SQLDelight driver; delete old `db`, `-wal`, `-shm`; move temp into place; reopen
  driver (or restart process); emit an event so screens reload.
- Run import/export in a scope that survives navigation (e.g. an application-scope
  CoroutineScope), with UI state observed from the screen.
- Export: run `PRAGMA wal_checkpoint(TRUNCATE)` (or use SQLite backup API) before
  copying.
- Log exceptions with stack traces, not just `e.message`
  (`ExportDataViewModel.kt:46`, `ImportDataViewModel.kt:43`,
  `ImportJAlcoMeterViewModel.kt:53`).

**Verify:** Export → add drinks → import the export → data reverts and UI refreshes
without restart. Import while navigating away mid-operation → no corruption.
Attempt importing a file with higher `user_version` → clear error, DB untouched.

---

## BUG-03 — Custom ViewModel scope has no SupervisorJob; `isActive` shadowing

**Severity:** High — silent failure class. **Effort:** Small. **Related:** ARCH-01.

**Problem:** `ui/composables/ViewModel.kt:10` is
`open class ViewModel : CoroutineScope by CoroutineScope(Dispatchers.Main), Disposable`.
- Plain `Job`: one failed child cancels the whole scope. Example: a DB exception in
  `HomeViewModel.loadTodaysDrinks` kills the 30-second BAC refresh loop
  (`screens/today/HomeViewModel.kt:88-96`) permanently; every later `launch` on the
  VM is a no-op; UI renders stale BAC with no error. androidx `viewModelScope` uses
  `SupervisorJob() + Dispatchers.Main.immediate` for exactly this reason.
- No `CoroutineExceptionHandler` anywhere in the app.
- `ViewModel.isActive` (`ViewModel.kt:12`) shadows
  `kotlinx.coroutines.CoroutineScope.isActive`. `while (isActive)` at
  `HomeViewModel.kt:90` resolves to the member, not the job — works only because
  `onDispose` sets both; a coroutine cancelled without disposal keeps member
  `isActive == true`.

**Fix:** `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, e -> log })`;
rename the member (e.g. `isDisposed`) or remove it in favor of the coroutine one.

**Verify:** Throw a test exception inside `loadTodaysDrinks`; confirm the refresh
loop keeps running and the error is logged.

---

## BUG-04 — `selectLatestDrinks` ordering is plan-dependent

**Severity:** Low-medium (downgraded during fix — see note). **Effort:** Trivial.

**Problem:** `composeApp/src/commonMain/sqldelight/fi/tuska/beerclock/database/DrinkRecord.sq:86-90`
used `SELECT DISTINCT producer, name, ... ORDER BY time DESC`. `time` is not in
the select list, so which row's `time` orders a deduplicated group is not defined
by SQL semantics — it depends on the query plan. Consumed via
`DrinkService.getLatestDrinks` (`drinks/DrinkService.kt:86-93`).

**Severity note (2026-07-23):** the original review claimed a concrete
misordering repro; re-verification with the real schema could NOT reproduce it —
with the `drinkRecord_time` index present, SQLite (3.51, JVM and CLI) walks the
index DESC and dedup keeps the latest row, producing correct order. The repro
likely omitted the index. The hazard is real but latent: iOS platform SQLite
versions or planner changes can silently change the order, since nothing in the
query contract guarantees it.

**Fix (applied):** `GROUP BY producer, name, category, quantity_liters, abv,
image ORDER BY MAX(time) DESC` — makes recency ordering contractual regardless
of plan. Regression tests in
`composeApp/src/androidUnitTest/kotlin/database/DrinkRecordQueriesTest.kt`
(note: they passed even pre-fix on JVM SQLite; they pin the contract, they do
not reproduce the original claim).

---

## BUG-05 — Hand-rolled Query flows: main-thread queries, throwing listener, silent drops

**Severity:** Medium. **Effort:** — **superseded by ARCH-03** (adopt
`app.cash.sqldelight:coroutines-extensions`). Listed here for the record.

**Problem:** `drinks/DrinkOperations.kt:79-103` hand-rolls `asFlow`/`asRowFlow`:
- Listener callback re-runs `executeAsList()`/`executeAsOne()` on whatever thread
  SQLDelight fires `notifyQueries` from — `flowOn` does not apply to listener
  callbacks, so even `flowOn(IO)`-wrapped call sites only move the *initial* query
  off-main.
- `asRowFlow`'s `executeAsOne()` throws if the row disappears (e.g. all drinks in
  an aggregate deleted) — uncaught, propagates out of the callback, cancels the
  collecting scope (compounds BUG-03). Affects `DrinkService.flowDrinkDetails`
  (`drinks/DrinkService.kt:105-117`).
- `trySend` result ignored — silent drop when the 64-slot buffer fills.
- Call sites executing on `Dispatchers.Main` with no `flowOn(IO)` at all:
  `DrinkService.flowUnitsForWeek` (`DrinkService.kt:77-84`, collected via `stateIn`
  in `screens/history/HistoryViewModel.kt:61-65`), `flowDrinkNotes`
  (`DrinkService.kt:119-133`), collected in
  `screens/library/DrinkLibraryViewModel.kt:114,122`.

**Fix:** See ARCH-03.

---

## BUG-06 — Foreign-key pragma applied to one connection only

**Severity:** Medium (iOS orphan rows). **Effort:** Small.

**Problem:** `di/Koin.kt:27-31` runs `PRAGMA foreign_keys = TRUE` once at startup
via a query (abusing a Koin `single` + `createdAtStart` as an init hook — see
ARCH-08). The pragma is per-connection. On iOS, `NativeSqliteDriver`
(`iosMain/kotlin/di/Koin.ios.kt:14-19`) pools connections, so
`mixedDrinkComponent ON DELETE CASCADE`
(`sqldelight/fi/tuska/beerclock/database/MixedDrink.sq:19`) is not guaranteed to
fire → orphaned component rows.

**Fix:** Enable FKs in driver configuration on both platforms:
- Android (`AndroidSqliteDriver`): requery `SupportSQLiteOpenHelper` callback /
  `onConfigure { setForeignKeyConstraintsEnabled(true) }`.
- iOS (`NativeSqliteDriver`): `DatabaseConfiguration(extendedConfig =
  DatabaseConfiguration.Extended(foreignKeyConstraints = true))`.
Then delete the pragma hack from `commonModule()`.

**Verify:** On iOS (or with a pooled test config): delete a mixed drink, confirm
its components are gone.

---

## BUG-07 — Day length hardcoded to 24 h — DST mismatch

**Severity:** Low (2 days/year, edge hours). **Effort:** Small.

**Problem:** `bac/InstantBacCalculator.kt:62` and
`bac/AbsorbEstimatingBacCalculator.kt:89` compute end-of-day as
`startOfDay.time + 24.hours`, while all DB range queries use local-time boundaries
(`drinks/DrinkTimeService.kt:79-100`). On DST-transition days (23 h / 25 h) the
BAC graph series and the drink list cover different intervals; drinks in the last
hour of a 25-hour day fall outside the graph/interpolation range.

**Fix:** Derive end-of-day the same way the DB queries do (next day's start via
`DrinkTimeService`, timezone-aware) instead of adding a fixed duration.

**Verify:** Unit test with a timezone/date pair spanning a DST change (e.g.
Europe/Helsinki last Sunday of October) — graph range must equal query range.
Blocked by / easier after ARCH-05 + TEST-02.

---

## BUG-08 — BAC interpolation returns 0 outside event range

**Severity:** Low. **Effort:** Small.

**Problem:** `bac/AlcoholAtTime.kt:27-31` — `interpolateFromList` returns
`alcoholGrams = 0.0` for any time at/after the last event or before the first.
After day rollover but before `HomeViewModel` reloads
(`screens/today/HomeViewModel.kt:116-131`), `bacStatus.atTime(now)` briefly
reports 0 even with residual BAC. Also `BacStatus.timeWhenBacAt`
(`bac/BacStatus.kt:32-43`) uses `Clock.System.now()` instead of the caller-supplied
time, making it non-deterministic/untestable.

**Fix:** After the last event, extrapolate using the burn-off slope (clamp at 0)
instead of returning 0; pass `now` into `timeWhenBacAt`.

**Verify:** Unit test: events ending at T with positive BAC; query T+30 min →
value follows burn-off line, not 0. (TEST-01/03 territory.)

---

## BUG-09 — `unixepoch()` breaks stated minimum-SQLite contract

**Severity:** Low (currently masked). **Effort:** Trivial.
**Resolution decided:** BUILD-09 chose the iOS 18 floor (2026-07-23) — fix is
option (a) below; no SQL changes needed.

**Problem:** `DrinkLibrary.sq:53,61,83,88` and `MixedDrink.sq:5` use
`unixepoch()`, added in SQLite 3.38. The dialect is pinned to `sqlite-3-30`
(`gradle/libs.versions.toml:81`) and both CLAUDE.md and the comment at
`drinks/DrinkOperations.kt:63-66` claim minimum SQLite 3.32.3 (iOS 14.1). Masked
today because `IPHONEOS_DEPLOYMENT_TARGET = 18.2`. The documented compatibility
contract is false and the dialect pin doesn't catch the violation.

**Fix:** Per BUILD-09 decision: either (a) raise dialect to `sqlite-3-38` and
update CLAUDE.md's SQLite note, or (b) keep the 3.32 floor and replace
`unixepoch()` with `strftime('%s','now')` (returns text — `CAST` as needed).

---

## BUG-10 — `getMixComponents` missing `ORDER BY ord`

**Severity:** Low — user-visible after reordering. **Effort:** Trivial.

**Problem:** `sqldelight/fi/tuska/beerclock/database/MixedDrink.sq:56-57` has no
`ORDER BY ord`, so components come back in rowid order.
`MixedDrinksService.updateDrinkMix` (`drinks/mix/MixedDrinksService.kt:46-83`)
deliberately rewrites `ord` by list index, but since reads ignore `ord`, reordering
never becomes visible.

**Fix:** Add `ORDER BY ord` to the query.

---

## BUG-11 — Non-atomic upsert-then-lookup in `insertDrinkInfo`

**Severity:** Low (single-user app, but pooled iOS driver makes it real).
**Effort:** Small.

**Problem:** `DrinkOperations.insertDrinkInfo` (`drinks/DrinkOperations.kt:52-72`)
performs upsert + id lookup as two statements with no transaction; caller
`DrinkService.insertDrinkInfo` (`drinks/DrinkService.kt:176-180`) doesn't wrap it
either. Similarly `DrinkOperations.insertDrink` relies on
`SELECT last_insert_rowid()` as a separate query — only safe inside a transaction
on pooled drivers (iOS). `DrinkService.kt:165-173` happens to wrap it; nothing
enforces that.

**Fix:** Move `transactionWithResult { }` *inside* the `DrinkOperations` functions
so correctness doesn't depend on the caller.

---

## BUG-12 — `UserStore` non-atomic read-modify-write; persistence skipped on cancellation

**Severity:** Low (latent — saved today by everything running on Main).
**Effort:** Small.

**Problem:** `UserStore.setState` (`settings/UserStore.kt:122-124`) does
`prefs.update(prefs.prefs.update())` — two concurrent setters can lose an update
(each `SettingsViewModel.saveX` is an independent `launch`,
`screens/settings/SettingsViewModel.kt:47-57`). Also, setters update in-memory
state first and then suspend into `Dispatchers.IO` to persist
(`UserStore.kt:116-120`); if the launching VM scope is disposed between the two
(screen closed right after an edit), memory and disk diverge silently.

**Fix:** Serialize mutations (a `Mutex`, or route all writes through a single
application-scope actor/flow); persist in a scope not tied to the composition
(application scope + `NonCancellable` for the write step).

---

## BUG-13 — iOS `getDeviceModel()` returns user-assigned device name

**Severity:** Low (wrong data + mildly personal). **Effort:** Trivial.

**Problem:** `iosMain/kotlin/util/AppVersion.ios.kt:16` returns
`UIDevice.currentDevice.name` — the user-assigned name ("Tuukka's iPhone"), not
the model. Android returns manufacturer + model. Shown on the About screen
(`screens/about/AboutScreen.kt:104`).

**Fix:** Use `UIDevice.currentDevice.model` (coarse) or `utsname().machine`
(specific model identifier).

---

## BUG-14 — `HomeViewModel` day-rollover can launch duplicate loads

**Severity:** Low. **Effort:** Small.

**Problem:** `screens/today/HomeViewModel.kt:126-131` — `updateBacStatus` fires
`launch { loadTodaysDrinks() }` every 30 s while `drinkDay != currentDrinkDay()`.
If a load takes > 30 s or fails, multiple concurrent loads interleave over the
`drinks` list mutation (`drinks.clear(); drinks.addAll(...)`,
`HomeViewModel.kt:107-109`). Main-dispatcher serialization makes corruption
unlikely, but duplicate loads are real.

**Fix:** Guard with an in-flight flag/Job (`if (loadJob?.isActive == true) return`)
or update `drinkDay` before launching.

---

## BUG-15 — `AlcoholAtTime.interpolate` drops target time on reversed arguments

**Found:** 2026-07-23 by TEST-00 pinning tests (not in the original review).
**Severity:** Low (latent — all current callers pass receiver-first).
**Status:** FIXED with the discovery commit.

**Problem:** `bac/AlcoholAtTime.kt:14` — the argument-normalizing branch
recursed as `other.interpolate(this, time)`, passing the receiver's own
timestamp instead of `atTime`. Calling `later.interpolate(earlier, t)` returned
the value at `later.time` (labelled with the wrong time), not at `t`. Latent
because `interpolateFromList` always passes the earlier event as receiver.

**Fix:** pass `atTime` through: `other.interpolate(this, atTime)`. Regression
assertion in `commonTest/kotlin/bac/AlcoholAtTimeTest.kt`.

---

## BUG-16 — iOS top/bottom bars consume double space (safe-area insets)

**Found:** 2026-07-23 by owner, manual iOS build after the BUILD-13 upgrade.
**Severity:** Medium for iOS (visual, not functional). **Effort:** Unknown until
investigated.

**Symptom:** empty space above the top bar and below the bottom bar, roughly
doubling each bar's height. Android is unaffected (verified on emulator).

**Context:** commit `2df7219` ("Tune window insets to allow all content to
show") hand-tuned window insets pre-review. Two competing hypotheses, both
open — the app was never released on iOS and the pre-upgrade iOS baseline was
not verified:
1. CMP 1.8 → 1.11 changed iOS safe-area handling, so the manual tuning now
   double-applies (upgrade regression).
2. The manual tuning was never correct on iOS (tuned against Android).

**Investigation path:** find the inset handling from `2df7219`'s diff
(`git show 2df7219`), likely in MainLayout/Scaffold code; try removing manual
safe-area padding on iOS and let CMP's Scaffold handle it; verify on iOS
simulator (needs Xcode build; owner verification or xcodebuild+simctl) AND
re-verify Android (the same code may be compensating correctly there).

**FIXED 2026-07-25** (commit `49c7e18`, owner-verified in simulator): neither
hypothesis — the doubling was on the Swift side. `ContentView.swift` had
only `.ignoresSafeArea(.keyboard)`, so SwiftUI inset the whole Compose view
to the safe area while Material3's bars applied safe-area insets again
inside it. Changed to `.ignoresSafeArea(.all)`: Compose spans the full
screen and applies the insets once. Common code untouched — Android
unaffected by construction.
