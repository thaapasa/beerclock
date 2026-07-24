package fi.tuska.beerclock.bac

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class BacEventSmootherTest {

    private val t0 = Instant.parse("2026-07-01T18:00:00Z")

    @Test
    fun smoothedSeriesStaysNonNegativeAndInRange() {
        val events = listOf(
            AlcoholAtTime(t0, 0.0),
            AlcoholAtTime(t0 + 1.hours, 0.0),
            AlcoholAtTime(t0 + 1.hours, 12.0), // instant drink: vertical step
            AlcoholAtTime(t0 + 2.hours, 4.5),
            AlcoholAtTime(t0 + 3.hours, 0.0),
        )
        val smoothed = BacEventSmoother.smooth(events, resolution = 10.minutes)

        assertTrue(smoothed.isNotEmpty())
        assertTrue(smoothed.all { it.alcoholGrams >= 0.0 })
        // Smoothing must not overshoot the raw extremes
        assertTrue(smoothed.all { it.alcoholGrams <= 12.0 })
        // Series stays within the original time range; resampling may drop up
        // to one resolution step at the end
        assertEquals(t0, smoothed.first().time)
        assertTrue(smoothed.last().time > t0 + 3.hours - 10.minutes - 1.minutes)
        assertTrue(smoothed.last().time <= t0 + 3.hours)
        // Evenly spaced, ascending
        assertEquals(smoothed.map { it.time }.sorted(), smoothed.map { it.time })
    }

    @Test
    fun flatSeriesStaysFlat() {
        val events = listOf(
            AlcoholAtTime(t0, 5.0),
            AlcoholAtTime(t0 + 2.hours, 5.0),
        )
        val smoothed = BacEventSmoother.smooth(events, resolution = 15.minutes)
        assertTrue(smoothed.all { kotlin.math.abs(it.alcoholGrams - 5.0) < 1e-9 })
    }
}
