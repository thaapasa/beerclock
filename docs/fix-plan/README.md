# Fix plan — external code review findings

Findings from a full-codebase review performed 2026-07-23 at commit `133f95e`.
All `file:line` references are from that commit — verify locations before editing,
they may have drifted.

## How to use this plan

- Each item has a stable ID (`BUG-xx`, `ARCH-xx`, `WEAR-xx`, `BUILD-xx`, `TEST-xx`).
  Reference the ID in commits and when asking an agent to pick up work.
- Details live in the category files below. Each item states: problem, evidence
  (file:line), suggested fix, and how to verify.
- When an item is done, tick it here and add the commit hash after the title.
- Items marked with dependencies should be done in the listed order; everything
  else is independent.
- Run `./gradlew check` after every item (this is what CI runs).

## Index

### Clear bugs — [bugs.md](bugs.md)

| Done | ID | Title | Severity |
|------|----|-------|----------|
| [x] | BUG-01 | Four preferences persisted but never loaded | High, user-visible |
| [x] | BUG-02 | DB import/export copies live SQLite file under open connection | High, data loss risk |
| [x] | BUG-03 | Custom ViewModel scope has no SupervisorJob; `isActive` shadowing | High |
| [x] | BUG-04 | `selectLatestDrinks` ordering is plan-dependent | Low-medium |
| [x] | BUG-05 | Hand-rolled Query flows: main-thread queries, throwing listener, silent drops | Medium (fixed by ARCH-03) |
| [x] | BUG-06 | Foreign-key pragma applied to one connection only | Medium (iOS) |
| [x] | BUG-07 | Day length hardcoded to 24 h — DST mismatch | Low |
| [x] | BUG-08 | BAC interpolation returns 0 outside event range | Low |
| [x] | BUG-09 | `unixepoch()` breaks stated minimum-SQLite contract | Low (see BUILD-09) |
| [x] | BUG-10 | `getMixComponents` missing `ORDER BY ord` | Low |
| [x] | BUG-11 | Non-atomic upsert-then-lookup in `insertDrinkInfo` | Low |
| [x] | BUG-12 | `UserStore` non-atomic read-modify-write; persistence skipped on cancellation | Low |
| [x] | BUG-13 | iOS `getDeviceModel()` returns user-assigned device name | Low |
| [x] | BUG-14 | `HomeViewModel` day-rollover can launch duplicate loads | Low |
| [x] | BUG-15 | `interpolate` drops target time on reversed args (found by TEST-00) | Low |
| [ ] | BUG-16 | iOS bars consume double space — safe-area insets (found post-upgrade) | Medium (iOS) |

### Wear OS — [wear.md](wear.md)

| Done | ID | Title | Severity |
|------|----|-------|----------|
| [x] | WEAR-01 | `DataListenerService` async work can be lost; no event type/path filtering | High |
| [x] | WEAR-02 | Watch never syncs on settings change or import; fresh install shows zeros | Medium |
| [x] | WEAR-03 | Never-invoked elvis lambda in `BeerWearViewModel`; inconsistent defaults | Medium (latent) |
| [x] | WEAR-04 | Wear payload triple-copied; BAC burn-off formula duplicated on watch | Medium |
| [x] | WEAR-05 | Localized context discarded — complication strings follow system locale | Low |
| [x] | WEAR-06 | Misc: frozen `defaultTime`, reflection in ComponentName, checked-in `.aab` | Low |

### Architecture — [architecture.md](architecture.md)

| Done | ID | Title | Effort |
|------|----|-------|--------|
| [~] | ARCH-01 | Retention bridge DONE (tab roots survive tabs/rotation); Voyager→Nav3 migration later | Large |
| [x] | ARCH-02 | Replace EventBus consume/replay choreography with app-level snackbar host | Medium |
| [x] | ARCH-03 | Replace hand-rolled Query flows with SQLDelight coroutines-extensions | Small |
| [ ] | ARCH-04 | Move service construction into Koin; constructor-inject | Medium |
| [~] | ARCH-05 | Decouple domain value objects from Koin (calculators DONE; drink value objects remain) | Medium |
| [~] | ARCH-06 | Calculator divergence now pinned by tests; structural merge deferred (see architecture.md) | Medium |
| [x] | ARCH-07 | Stop caching `Strings.get()` in ViewModel fields | Small |
| [~] | ARCH-08 | Housekeeping: d/e/j/k done; a (ThemeViewModel), b (navigator-in-VM), f (button gating), g (context patterns), h (LaunchedEffects), i remain | Small each |

### Build & tooling — [build.md](build.md)

| Done | ID | Title |
|------|----|-------|
| [x] | BUILD-01 | Remove dead `kapt` plugin |
| [x] | BUILD-02 | Use catalog alias for parcelize plugin |
| [x] | BUILD-03 | Remove hand-pinned androidx Compose artifacts from androidMain |
| [x] | BUILD-04 | wearOs: delete ignored `composeOptions`, modernize `kotlinOptions`, fix BOM bypass |
| [x] | BUILD-05 | Prune ~10 unused version-catalog entries |
| [x] | BUILD-06 | gradle.properties: drop `kotlin.native.cacheKind=none`, add parallel |
| [x] | BUILD-07 | settings.gradle.kts: drop unused feature preview, scope JitPack repo |
| [x] | BUILD-08 | CI: temurin, Gradle caching, wrapper validation, iOS compile job |
| [x] | BUILD-09 | Decide iOS floor: deployment target 18.2 vs SQLite 3.30 dialect pin |
| [x] | BUILD-10 | Upgrade SQLDelight to 2.1.x; remove `stately-common` workaround |
| [ ] | BUILD-11 | Sync iOS version numbers from version catalog |
| [x] | BUILD-12 | Delete leftover `composeApp/src/main/` and dead resources srcDir |
| [x] | BUILD-13 | Upgrade Kotlin / Compose Multiplatform / AGP / deps to latest |

### Tests — [testing.md](testing.md)

| Done | ID | Title |
|------|----|-------|
| [x] | TEST-00 | Test harness: JVM test deps, Koin bootstrap, in-memory DB helper |
| [x] | TEST-01 | Unit tests for BAC formulas and calculators |
| [x] | TEST-02 | Unit tests for DrinkTimeService / time boundary logic |
| [x] | TEST-03 | Unit tests for interpolation, smoothing, unit math |
| [~] | TEST-04 | Instrumented tests: import/export DONE, UI smoke DONE; real-DB migration tests remain |

## Decisions (owner, 2026-07-23)

- **BUILD-09:** embrace iOS 18 floor — bump SQLDelight dialect to 3.38, keep
  deployment target 18.2. Closes BUG-09 without SQL changes.
- **ARCH-01 (revised 2026-07-23):** retention via small ScreenViewModelStore
  bridge now; migrate Voyager → androidx Navigation 3 (with real androidx
  ViewModels) as its own project once Nav3 multiplatform matures. Recorded in
  CLAUDE.md so new code doesn't deepen Voyager coupling.
- **TEST-04 scope:** instrumented tests for import/export (BUG-02), real-DB
  migrations, and UI smoke flows. No Wear instrumented tests.
- **Autonomous work scope:** agent works steps 1–3 below on a branch with its
  own commits (one item or coherent group per commit, ID in message), then
  stops for review before the version upgrade (step 4). Instrumented tests run
  manually against the owner's emulator, never in CI.

## Agreed order (decided 2026-07-23)

Tests come first (safety net for everything after, including the version
upgrade), build cleanup precedes the upgrade (dead config breaks or confuses
new tooling), large refactors come last so they target post-upgrade APIs.

1. **Test harness + pinning tests:** TEST-00, then failing tests for
   BUG-01/04/07/08/10 plus the BAC fixture checks from TEST-01. Tests are pure
   domain + in-memory SQLite, so they survive the upgrade unchanged. TEST-04
   instrumented suites are written alongside the items they pin (BUG-02,
   ARCH-01/02), not up front — but the UI smoke flows can start early.
2. **Trivial bug fixes, test-first:** BUG-01, BUG-04, BUG-10, WEAR-03 — write
   the failing test (where JVM-testable), fix, green.
3. **Pre-upgrade build hygiene:** BUILD-01, BUILD-03 (mandatory before the
   bump — pinned androidx artifacts skew against a new CMP version), BUILD-04,
   BUILD-05, BUILD-06, BUILD-07, BUILD-08 (CI caching pays off during upgrade
   iteration).
4. **Version upgrade:** BUILD-13, including the BUILD-09 floor decision and
   BUILD-10 (SQLDelight 2.1 removes the stately workaround). Check the
   compatibility notes linked in the repo README and `diary/Troubleshooting.md`
   for known build failure workarounds.
5. **Stability layer:** BUG-03 (VM scope), ARCH-03 (subsumes BUG-05), BUG-06.
6. **Data safety:** BUG-02 (import/export).
7. **Wear correctness:** WEAR-01, WEAR-02, then WEAR-04.
8. **Testability chain:** ARCH-05 (removes Koin bootstrap noise from tests) →
   full TEST-01/02/03 → ARCH-06 with tests as a safety net.
9. **Larger refactors:** ARCH-01 (direction decided: androidx
   lifecycle-viewmodel; executed post-upgrade so it targets current APIs),
   ARCH-02, ARCH-04. Write the TEST-04 UI smoke flows before starting these.

Not on the critical path, any session can pick up: remaining BUG/WEAR/ARCH-08
items.

### Testability map (JVM, no emulator — decided 2026-07-23)

CI-runnable regression tests are feasible for: BUG-01, BUG-03, BUG-04, BUG-05,
BUG-07, BUG-08, BUG-10, BUG-11, BUG-14, WEAR-03, WEAR-04 (watch formula).
Not JVM-testable (verify manually or by inspection): BUG-02 core file swap
(extracted logic *is* testable), BUG-06 (iOS connection pooling), BUG-09,
BUG-13, WEAR-01/02/05. Details in [testing.md](testing.md) under TEST-00.

## Review context

Review was done by four parallel reviewers covering: build/structure,
architecture/DI/navigation, domain logic/database, platform-specific/Wear/iOS.
What was checked and found sound (no action needed):

- BAC math constants: alcohol density 789 g/L, Vd multipliers 0.71/0.58,
  burn-off β = 0.15 g/L/h, `cl·%/10000` liter conversion, SQL unit multiplier
  (`789/gramsPerUnit`). Verified: 0.33 L × 4.6 % ≈ 1.0 Finnish unit.
- SQLDelight migrations `1.sqm`–`4.sqm` checked against schema snapshot
  `databases/1.db` — correct, including the `1.sqm` table rebuild.
- expect/actual layout and platform gating (`isWatchSupported()` etc.) —
  idiomatic; iOS degradation is mostly visible, not silent.
- Phone app manifest: minimal, no extra permissions — consistent with the
  privacy principles in CLAUDE.md.
