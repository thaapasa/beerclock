package fi.tuska.beerclock.bac

import kotlin.test.Ignore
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
    @Ignore // BUG-08: enable once interpolateFromList extrapolates past the last event
    fun extrapolatesBurnOffAfterLastEvent() {
        // Desired behavior: after the last event, follow the burn-off slope of
        // the last segment (clamped at 0) instead of reporting 0 immediately.
        // With 70 kg male prefs the burn-off is 7.455 g/h.
        val list = listOf(
            AlcoholAtTime(t0, 20.0),
            AlcoholAtTime(t0 + 1.hours, 20.0 - 7.455),
        )
        val at = AlcoholAtTime.interpolateFromList(list, t0 + 2.hours)
        assertEquals(20.0 - 2 * 7.455, at.alcoholGrams, 1e-6)
    }

    @Test
    @Ignore // BUG-08: enable once interpolateFromList handles times before the first event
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
