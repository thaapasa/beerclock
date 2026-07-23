package fi.tuska.beerclock.bac

import fi.tuska.beerclock.settings.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class AbsorbEstimatingBacCalculatorTest {

    private val prefs = UserPreferences() // 70 kg male → burn-off 7.455 g/h
    private val t0 = Instant.parse("2026-07-01T18:00:00Z")

    @Test
    fun alcoholRisesDuringAbsorptionThenFalls() {
        val calc = AbsorbEstimatingBacCalculator(prefs, t0, 0.0)
        calc.update(t0, 12.0)
        calc.update(t0 + 6.hours)
        val events = calc.list()

        val peak = events.maxBy { it.alcoholGrams }
        // Absorption is spread over time: the peak is after the drink time...
        assertTrue(peak.time > t0)
        // ...but the full dose is never exceeded, and some is burned during
        // absorption, so the peak stays below the nominal dose
        assertTrue(peak.alcoholGrams < 12.0)
        assertTrue(peak.alcoholGrams > 0.0)
        // Monotone decline after the peak
        val afterPeak = events.filter { it.time >= peak.time }
        assertEquals(
            afterPeak.map { it.alcoholGrams }.sortedDescending(),
            afterPeak.map { it.alcoholGrams },
        )
        // Everything burned off well before six hours
        assertEquals(0.0, calc.get().alcoholGrams, 1e-9)
    }

    @Test
    fun burnOffRateMatchesInstantCalculator() {
        // Divergence guard (see ARCH-06): both calculators must burn alcohol
        // at the same rate once absorption is complete. Start both fully
        // absorbed and compare after an hour.
        val instant = InstantBacCalculator(prefs, t0, 20.0)
        instant.update(t0 + 1.hours)
        val estimating = AbsorbEstimatingBacCalculator(prefs, t0, 20.0)
        estimating.update(t0 + 1.hours)
        assertEquals(
            instant.get().alcoholGrams,
            estimating.get().alcoholGrams,
            1e-9,
        )
    }

    @Test
    fun neverGoesNegative() {
        val calc = AbsorbEstimatingBacCalculator(prefs, t0, 5.0)
        calc.update(t0 + 12.hours)
        assertTrue(calc.list().all { it.alcoholGrams >= 0.0 })
        assertEquals(0.0, calc.get().alcoholGrams, 1e-9)
    }
}
