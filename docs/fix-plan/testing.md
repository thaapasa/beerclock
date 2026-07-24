# Test coverage

State at commit `133f95e`: `composeApp/src/commonTest` contains exactly one file —
`kotlin/util/NumbersTest.kt`, one test for `Int.zeroPad`. `androidInstrumentedTest`
covers only screen parcelization (3 files, not run in CI). The BAC math is pure
and trivially testable; the only obstacle is Koin coupling in the value objects.

**Decided approach (2026-07-23):** do NOT wait for ARCH-05. Bootstrap Koin with
a test module in `@BeforeTest` (TEST-00) and write pinning tests *before* any
refactor or version upgrade — the tests are the safety net for both. ARCH-05
later removes the bootstrap noise; the assertions stay.

Tests live in `composeApp/src/commonTest/kotlin/` (remember: no package dir
prefix) and run on the JVM via
`./gradlew :composeApp:testDebugUnitTest --tests '<class>'` or `./gradlew check`.

Reference values verified during review (use as fixtures): alcohol density
789 g/L; volume-of-distribution multipliers 0.71 (male) / 0.58 (female);
burn-off β = 0.15 g/L/h; liter conversion `cl·%/10000`; SQL unit multiplier
`789 / gramsPerUnit`; sanity check 0.33 L × 4.6 % ≈ 1.0 Finnish unit
(gramsPerUnit = 12).

---

## TEST-00 — Test harness setup

**Effort:** Small. **Blocks:** all other TEST items and test-first bug fixes.

**Status: DONE 2026-07-24** (commit `29fa12f`).

Everything runs on the JVM via the existing `commonTest` → `testDebugUnitTest`
path (`./gradlew check`), so it works on GitHub Actions with no emulator.

Pieces:

1. **Test dependencies** (commonTest / androidUnitTest as appropriate):
   - `app.cash.sqldelight:sqlite-driver` (JdbcSqliteDriver — in-memory SQLite
     on the JVM; add to the version catalog next to the existing sqldelight
     entries)
   - `org.jetbrains.kotlinx:kotlinx-coroutines-test` (`Dispatchers.setMain`,
     `runTest`)
   - optional: `app.cash.turbine:turbine` for Flow assertions
2. **In-memory DB helper:** function creating a `JdbcSqliteDriver`
   (`IN_MEMORY`), applying `BeerDatabase.Schema.create`, returning the
   database + driver. Used by query-level tests (BUG-04/10/11) and flow tests
   (ARCH-03). Note: JVM SQLite version differs from the pinned 3.30 dialect
   floor — fine for tests, but don't let a test rely on ≥3.38 functions the
   app can't use (see BUG-09/BUILD-09).
3. **Koin test bootstrap:** `@BeforeTest startKoin` with a test module
   providing a fake in-memory `PreferenceStore` and fixed
   `GlobalUserPreferences` (known weight/gender/gramsPerUnit so BAC fixtures
   are deterministic); `@AfterTest stopKoin`. Needed because domain objects
   resolve prefs at construction (see ARCH-05 — which later makes this
   bootstrap unnecessary; keep the helper in one file so it's easy to delete).
4. **Dispatcher discipline:** custom `ViewModel` hardcodes `Dispatchers.Main`
   (`ui/composables/ViewModel.kt:10`) — VM-level tests (BUG-03/14) need
   `Dispatchers.setMain(StandardTestDispatcher())`.

**Which bugs get pinning tests** (write the failing test first, then fix):
BUG-01 (UserStore save/load round-trip via fake store), BUG-03 (child failure
doesn't kill scope), BUG-04/10/11 (in-memory DB query assertions), BUG-05
(flow behavior — lands with ARCH-03), BUG-07 (DST day, Europe/Helsinki),
BUG-08 (extrapolation past last event), BUG-14 (no duplicate loads), WEAR-03 /
WEAR-04 watch burn-off formula (plain unit tests in the `wearOs` module).

Not JVM-testable — do not attempt, verify per item instructions instead:
BUG-02 live-file swap (but extracted validation/swap logic IS testable against
plain temp files), BUG-06 (iOS driver pooling), BUG-09 (build contract),
BUG-13 (iOS actual), WEAR-01/02/05 (Android service lifecycle / locale
resources).

**Verify:** `./gradlew check` runs the new tests and fails/passes as expected;
CI (ubuntu runner) green.

---

## TEST-01 — BAC formulas and calculators

**Status: DONE 2026-07-24** (commit `058b64b`).

Targets: `bac/BacFormulas`, `InstantBacCalculator`, `AbsorbEstimatingBacCalculator`,
`AlcoholRemaining`.

Cases:
- Known-value checks with the fixtures above (grams of alcohol for a given
  volume/ABV; BAC for given grams/weight/gender; units conversion).
- Burn-off over time: BAC at T+n hours = BAC(T) − n·β/Vd, clamped at 0.
- Divergence guard: `AlcoholRemaining` vs `AbsorbEstimating` burn-off rate —
  currently computed two different ways (see ARCH-06); a test pinning both makes
  the planned merge safe.
- Absorption model: drink consumed over a duration — monotone rise then fall,
  peak location sane.

## TEST-02 — DrinkTimeService / time boundaries

**Status: DONE 2026-07-24** (commit `058b64b`).

Targets: `drinks/DrinkTimeService` (start-of-day / "drinking day" / week ranges,
`DrinkTimeService.kt:79-100`), `util/TimeInterval`, `util/Time.kt:73-83`
(`firstDayOfWeek` — week-of-year arithmetic crossing locale/year boundaries).

Cases:
- Drinking-day boundary: drinks before/after the configured day-change hour land
  on the right day.
- Week ranges across year boundary (ISO week 52/53 → 1) and locale first-day
  differences.
- DST transitions (Europe/Helsinki, last Sundays of March/October): day length
  23/25 h — this is the regression test for BUG-07 (graph range must equal DB
  query range).
- Pass explicit `TimeZone`/clock (requires ARCH-05's parameterization).

## TEST-03 — Interpolation, smoothing, unit math

**Status: DONE 2026-07-24** (commit `058b64b`).

Targets: `bac/AlcoholAtTime.interpolateFromList` (`AlcoholAtTime.kt:27-31`),
`bac/BacEventSmoother`, `bac/BacStatus.timeWhenBacAt` (`BacStatus.kt:32-43`),
SQL unit-multiplier math (`settings/UserPreferences.kt:77-78`).

Cases:
- Interpolation inside range: linear between events.
- Outside range: currently returns 0 (BUG-08) — write the test for the *desired*
  behavior (burn-off extrapolation, clamped at 0) and fix together with BUG-08.
- `timeWhenBacAt`: deterministic once it takes `now` as a parameter (BUG-08 fix);
  target below current BAC → time in future per burn-off; target above → never/now
  semantics defined and tested.
- Smoother: output preserves totals, no negative values, stable on empty/single
  event lists.
- Unit multiplier: DB-stored `quantity_liters * abv` fraction × multiplier equals
  `BacFormulas` units for the same drink.

---

## TEST-04 — Instrumented tests (manual, emulator required) [SCOPE DECIDED 2026-07-23]

**Effort:** Medium. **Not run in CI** — run manually against a connected
emulator/device: `./gradlew :composeApp:connectedDebugAndroidTest`. Tests live
in `composeApp/src/androidInstrumentedTest/kotlin/` (3 parcelization test files
already exist there as examples of the setup).

**Status: DONE 2026-07-24** (commits `78d875d` UI smoke, `aac86d7` real-DB
migrations; import/export tests in `DataBackupTest` came with BUG-02).

Scope decided by owner (2026-07-23); Wear sync instrumented tests explicitly
out of scope (no Wear emulator) — WEAR items verified manually per wear.md.

1. **BUG-02 import/export round-trip** (write before/alongside the BUG-02 fix):
   - export → add/modify drinks → import the export → data reverts, UI/query
     layer sees reverted data without process restart;
   - import a file with higher `PRAGMA user_version` → rejected with clear
     error, live DB untouched;
   - WAL handling: force a checkpointable state (write, keep connection open),
     export, verify the copy contains the latest writes;
   - cancellation: navigate away mid-import → DB not corrupted (openable,
     `PRAGMA integrity_check` passes).
   Uses real files in the app's data dir on device — exactly what JVM tests
   cannot cover.
2. **Real-DB migration tests**: seed an on-device DB at schema version 1
   (from `databases/1.db` snapshot semantics), run migrations via the real
   requery `AndroidSqliteDriver`, assert `user_version`, FK integrity
   (`PRAGMA foreign_key_check`), and row survival. Complements the build-time
   `verifySqlDelightMigration` (which checks schema shape, not data).
3. **UI smoke flows** (Compose UI tests): add drink → appears on Home list +
   snackbar shown; navigate all bottom-bar tabs without crash. Purpose: pin
   behavior before/after the ARCH-01 (ViewModel) and ARCH-02 (snackbar host)
   refactors — write these BEFORE starting those items.

**Verify:** suite green on emulator before and after each related fix/refactor.
