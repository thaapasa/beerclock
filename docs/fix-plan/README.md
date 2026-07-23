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
| [ ] | BUG-01 | Four preferences persisted but never loaded | High, user-visible |
| [ ] | BUG-02 | DB import/export copies live SQLite file under open connection | High, data loss risk |
| [ ] | BUG-03 | Custom ViewModel scope has no SupervisorJob; `isActive` shadowing | High |
| [ ] | BUG-04 | `selectLatestDrinks` ordering is wrong | Medium |
| [ ] | BUG-05 | Hand-rolled Query flows: main-thread queries, throwing listener, silent drops | Medium (fixed by ARCH-03) |
| [ ] | BUG-06 | Foreign-key pragma applied to one connection only | Medium (iOS) |
| [ ] | BUG-07 | Day length hardcoded to 24 h — DST mismatch | Low |
| [ ] | BUG-08 | BAC interpolation returns 0 outside event range | Low |
| [ ] | BUG-09 | `unixepoch()` breaks stated minimum-SQLite contract | Low (see BUILD-09) |
| [ ] | BUG-10 | `getMixComponents` missing `ORDER BY ord` | Low |
| [ ] | BUG-11 | Non-atomic upsert-then-lookup in `insertDrinkInfo` | Low |
| [ ] | BUG-12 | `UserStore` non-atomic read-modify-write; persistence skipped on cancellation | Low |
| [ ] | BUG-13 | iOS `getDeviceModel()` returns user-assigned device name | Low |
| [ ] | BUG-14 | `HomeViewModel` day-rollover can launch duplicate loads | Low |

### Wear OS — [wear.md](wear.md)

| Done | ID | Title | Severity |
|------|----|-------|----------|
| [ ] | WEAR-01 | `DataListenerService` async work can be lost; no event type/path filtering | High |
| [ ] | WEAR-02 | Watch never syncs on settings change or import; fresh install shows zeros | Medium |
| [ ] | WEAR-03 | Never-invoked elvis lambda in `BeerWearViewModel`; inconsistent defaults | Medium (latent) |
| [ ] | WEAR-04 | Wear payload triple-copied; BAC burn-off formula duplicated on watch | Medium |
| [ ] | WEAR-05 | Localized context discarded — complication strings follow system locale | Low |
| [ ] | WEAR-06 | Misc: frozen `defaultTime`, reflection in ComponentName, checked-in `.aab` | Low |

### Architecture — [architecture.md](architecture.md)

| Done | ID | Title | Effort |
|------|----|-------|--------|
| [ ] | ARCH-01 | Adopt retained ViewModel story (fixes state loss on nav/rotation) | Large |
| [ ] | ARCH-02 | Replace EventBus consume/replay choreography with app-level snackbar host | Medium |
| [ ] | ARCH-03 | Replace hand-rolled Query flows with SQLDelight coroutines-extensions | Small |
| [ ] | ARCH-04 | Move service construction into Koin; constructor-inject | Medium |
| [ ] | ARCH-05 | Decouple domain value objects from Koin/GlobalUserPreferences | Medium |
| [ ] | ARCH-06 | Merge three BAC calculators into one with pluggable absorption model | Medium |
| [ ] | ARCH-07 | Stop caching `Strings.get()` in ViewModel fields | Small |
| [ ] | ARCH-08 | Housekeeping: ThemeViewModel, navigator-in-VM, init hack, logging, dead code | Small each |

### Build & tooling — [build.md](build.md)

| Done | ID | Title |
|------|----|-------|
| [ ] | BUILD-01 | Remove dead `kapt` plugin |
| [ ] | BUILD-02 | Use catalog alias for parcelize plugin |
| [ ] | BUILD-03 | Remove hand-pinned androidx Compose artifacts from androidMain |
| [ ] | BUILD-04 | wearOs: delete ignored `composeOptions`, modernize `kotlinOptions`, fix BOM bypass |
| [ ] | BUILD-05 | Prune ~10 unused version-catalog entries |
| [ ] | BUILD-06 | gradle.properties: drop `kotlin.native.cacheKind=none`, add parallel |
| [ ] | BUILD-07 | settings.gradle.kts: drop unused feature preview, scope JitPack repo |
| [ ] | BUILD-08 | CI: temurin, Gradle caching, wrapper validation, iOS compile job |
| [ ] | BUILD-09 | Decide iOS floor: deployment target 18.2 vs SQLite 3.30 dialect pin |
| [ ] | BUILD-10 | Upgrade SQLDelight to 2.1.x; remove `stately-common` workaround |
| [ ] | BUILD-11 | Sync iOS version numbers from version catalog |
| [ ] | BUILD-12 | Delete leftover `composeApp/src/main/` and dead resources srcDir |

### Tests — [testing.md](testing.md)

| Done | ID | Title |
|------|----|-------|
| [ ] | TEST-01 | Unit tests for BAC formulas and calculators |
| [ ] | TEST-02 | Unit tests for DrinkTimeService / time boundary logic |
| [ ] | TEST-03 | Unit tests for interpolation, smoothing, unit math |

## Suggested order

1. **Quick, user-visible wins:** BUG-01, BUG-04, BUG-10, WEAR-03.
2. **Stability layer:** BUG-03 (VM scope), then ARCH-03 (which subsumes BUG-05),
   then BUG-06.
3. **Data safety:** BUG-02 (import/export).
4. **Wear correctness:** WEAR-01, WEAR-02, then WEAR-04.
5. **Testability chain:** ARCH-05 → TEST-01/02/03 (tests need Koin decoupling
   first), then ARCH-06 with tests as a safety net.
6. **Larger refactors:** ARCH-01, ARCH-02, ARCH-04.
7. **Build hygiene:** BUILD-xx items are independent and safe any time;
   BUILD-09 gates BUG-09; BUILD-10 is prerequisite work for future version bumps.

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
