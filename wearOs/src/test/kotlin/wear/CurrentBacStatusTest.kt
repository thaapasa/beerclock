package fi.tuska.beerclock.wear

import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The watch re-implements the phone's burn-off math (see
 * shared/wear-api/README.md for why the formula exists on both sides). These
 * tests pin it to the same reference values used by the phone-side
 * BacFormulas tests: Vd 49.7 L (70 kg male), β = 0.15 g/L/h
 * → burn-off 7.455 g/h.
 */
class CurrentBacStatusTest {

    private val t0 = Instant.parse("2026-07-01T18:00:00Z")

    private fun status(alcoholGrams: Double) = CurrentBacStatus(
        languageTag = "fi",
        time = t0,
        dailyUnits = 3.0,
        maxDailyUnits = 7.0,
        dayEndTime = t0.plus(8, ChronoUnit.HOURS),
        alcoholGrams = alcoholGrams,
        volumeOfDistribution = 49.7,
        maxBac = 1.5,
    )

    @Test
    fun bacMatchesPhoneFormula() {
        // 11.977 g (one 33 cl 4.6% beer) in 49.7 L ≈ 0.241 per mille
        assertEquals(0.241, status(11.977).bacAtTime(t0), 0.001)
    }

    @Test
    fun bacBurnsOffAtPhoneRate() {
        val s = status(20.0)
        val afterOneHour = s.bacAtTime(t0.plus(1, ChronoUnit.HOURS))
        assertEquals((20.0 - 7.455) / 49.7, afterOneHour, 1e-6)
    }

    @Test
    fun bacNeverGoesNegative() {
        val s = status(5.0)
        assertEquals(0.0, s.bacAtTime(t0.plus(12, ChronoUnit.HOURS)), 1e-9)
    }

    @Test
    fun bacBeforeStatusTimeIsUnburned() {
        val s = status(10.0)
        assertEquals(10.0 / 49.7, s.bacAtTime(t0.minus(1, ChronoUnit.HOURS)), 1e-9)
    }

    @Test
    fun dailyUnitsResetAtDayEnd() {
        val s = status(10.0)
        assertEquals(3.0, s.dailyUnitsAtTime(t0), 1e-9)
        assertEquals(0.0, s.dailyUnitsAtTime(s.dayEndTime), 1e-9)
    }
}
