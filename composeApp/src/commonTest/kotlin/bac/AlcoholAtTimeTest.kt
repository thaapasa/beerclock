package fi.tuska.beerclock.bac

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class AlcoholAtTimeTest {

    private val t0 = Instant.parse("2026-07-01T18:00:00Z")

    @Test
    fun interpolatesLinearlyBetweenEvents() {
        val a = AlcoholAtTime(t0, 10.0)
        val b = AlcoholAtTime(t0 + 2.hours, 0.0)
        assertEquals(5.0, a.interpolate(b, t0 + 1.hours).alcoholGrams, 1e-9)
        // BUG-15: reversed receiver order must interpolate at the same time
        val reversed = b.interpolate(a, t0 + 1.hours)
        assertEquals(t0 + 1.hours, reversed.time)
        assertEquals(5.0, reversed.alcoholGrams, 1e-9)
    }

    @Test
    fun interpolatesFromListInsideRange() {
        val list = listOf(
            AlcoholAtTime(t0, 0.0),
            AlcoholAtTime(t0 + 1.hours, 12.0),
            AlcoholAtTime(t0 + 3.hours, 6.0),
        )
        val at = AlcoholAtTime.interpolateFromList(list, t0 + 2.hours)
        assertEquals(9.0, at.alcoholGrams, 1e-9)
    }

    @Test
    fun extrapolatesBurnOffAfterLastEvent() {
        // BUG-08: after the last event, follow the caller-supplied burn-off
        // rate (clamped at 0) instead of reporting 0 immediately.
        val list = listOf(
            AlcoholAtTime(t0, 20.0),
            AlcoholAtTime(t0 + 1.hours, 20.0 - 7.455),
        )
        val at = AlcoholAtTime.interpolateFromList(list, t0 + 2.hours, burnOffGramsPerHour = 7.455)
        assertEquals(20.0 - 2 * 7.455, at.alcoholGrams, 1e-6)
        // Clamped at zero far in the future
        val later = AlcoholAtTime.interpolateFromList(list, t0 + 24.hours, burnOffGramsPerHour = 7.455)
        assertEquals(0.0, later.alcoholGrams, 1e-9)
    }

    @Test
    fun timeBeforeFirstEventReportsFirstKnownValue() {
        val list = listOf(
            AlcoholAtTime(t0, 10.0),
            AlcoholAtTime(t0 + 1.hours, 5.0),
        )
        // Before the recorded range there is no information; the first known
        // value is a less wrong answer than 0.
        val at = AlcoholAtTime.interpolateFromList(list, t0 - 1.hours)
        assertEquals(10.0, at.alcoholGrams, 1e-9)
    }
}
