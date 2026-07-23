# Test coverage

State at commit `133f95e`: `composeApp/src/commonTest` contains exactly one file —
`kotlin/util/NumbersTest.kt`, one test for `Int.zeroPad`. `androidInstrumentedTest`
covers only screen parcelization (3 files, not run in CI). The BAC math is pure
and trivially testable; the only obstacle is Koin coupling in the value objects.

**Prerequisite for most items: ARCH-05** (decouple domain objects from
`GlobalUserPreferences`/Koin so they can be constructed in plain unit tests).
Until then, tests would need a Koin bootstrap in `@BeforeTest` — possible but
noisy; prefer doing ARCH-05 first.

Tests live in `composeApp/src/commonTest/kotlin/` (remember: no package dir
prefix) and run on the JVM via
`./gradlew :composeApp:testDebugUnitTest --tests '<class>'` or `./gradlew check`.

Reference values verified during review (use as fixtures): alcohol density
789 g/L; volume-of-distribution multipliers 0.71 (male) / 0.58 (female);
burn-off β = 0.15 g/L/h; liter conversion `cl·%/10000`; SQL unit multiplier
`789 / gramsPerUnit`; sanity check 0.33 L × 4.6 % ≈ 1.0 Finnish unit
(gramsPerUnit = 12).

---

## TEST-01 — BAC formulas and calculators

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
