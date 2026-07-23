package fi.tuska.beerclock.bac

import fi.tuska.beerclock.testutil.startTestKoin
import fi.tuska.beerclock.testutil.stopTestKoin
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class InstantBacCalculatorTest {

    // Default test prefs: 70 kg male → burn-off 7.455 g/h
    private val burnOff = 7.455
    private val t0 = Instant.parse("2026-07-01T18:00:00Z")

    @BeforeTest
    fun setup() {
        startTestKoin()
    }

    @AfterTest
    fun teardown() {
        stopTestKoin()
    }

    @Test
    fun burnsOffLinearly() {
        val calc = InstantBacCalculator(t0, 10.0)
        calc.update(t0 + 1.hours)
        assertEquals(10.0 - burnOff, calc.get().alcoholGrams, 1e-9)
    }

    @Test
    fun addingDrinkIncreasesAlcohol() {
        val calc = InstantBacCalculator(t0, 0.0)
        calc.update(t0 + 1.hours, 12.0)
        assertEquals(12.0, calc.get().alcoholGrams, 1e-9)
        calc.update(t0 + 2.hours, 12.0)
        assertEquals(12.0 - burnOff + 12.0, calc.get().alcoholGrams, 1e-9)
    }

    @Test
    fun recordsZeroCrossingEvent() {
        val calc = InstantBacCalculator(t0, 10.0)
        // 10 g burns off in ~1.34 h; update well past that
        calc.update(t0 + 5.hours)
        assertEquals(0.0, calc.get().alcoholGrams, 1e-9)
        val events = calc.list()
        // An intermediate event must mark the moment alcohol hit zero, so the
        // graph shows the true zero point instead of interpolating past it.
        val zeroCrossing = events.first { it.alcoholGrams == 0.0 }
        val expectedZeroAt = t0 + BacFormulas.timeToBurnAlcohol(10.0, burnOff)
        assertEquals(expectedZeroAt, zeroCrossing.time)
        assertTrue(zeroCrossing.time < t0 + 5.hours)
    }

    @Test
    fun eventsAreInAscendingTimeOrder() {
        val calc = InstantBacCalculator(t0, 0.0)
        calc.update(t0 + 1.hours, 12.0)
        calc.update(t0 + 3.hours, 24.0)
        calc.update(t0 + 10.hours)
        val events = calc.list()
        assertEquals(events.map { it.time }.sorted(), events.map { it.time })
        assertTrue(events.all { it.alcoholGrams >= 0.0 })
    }
}
