# Shared wear data-layer contract

This directory is compiled into BOTH the phone app (`composeApp` androidMain)
and the watch app (`wearOs`) via `srcDir` includes in their build files. It
must contain only the phone↔watch data-layer contract — path, keys, shared
defaults — with no other dependencies.

Rationale (WEAR-04 in docs/fix-plan): the DataMap keys were previously
string-duplicated in three files across the two apps, so a typo desynced the
watch silently. The BAC burn-off formula itself still exists on both sides
(commonMain cannot include Android sources); its equality is pinned by
`wearOs/src/test/kotlin/wear/CurrentBacStatusTest.kt` against the phone-side
reference values.

Revisit when the AGP 9 module restructure happens (see BUILD-13 follow-ups) —
this should then become a proper shared library module.
