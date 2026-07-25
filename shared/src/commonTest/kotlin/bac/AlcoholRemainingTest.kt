package fi.tuska.beerclock.bac

import fi.tuska.beerclock.settings.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class AlcoholRemainingTest {

    private val prefs = UserPreferences()
    private val t0 = Instant.parse("2026-07-01T18:00:00Z")

    @Test
    fun matchesInstantCalculatorEndState() {
        // AlcoholRemaining is InstantBacCalculator minus event recording;
        // their end states must always agree (see ARCH-06)
        val remaining = AlcoholRemaining(prefs, t0, 0.0)
        val instant = InstantBacCalculator(prefs, t0, 0.0)
        listOf(
            t0 + 1.hours to 12.0,
            t0 + 2.hours to 24.0,
            t0 + 8.hours to 0.0,
        ).forEach { (time, grams) ->
            remaining.update(time, grams)
            instant.update(time, grams)
            assertEquals(instant.get().alcoholGrams, remaining.get().alcoholGrams, 1e-9)
        }
    }

    @Test
    fun forDrinksOnEmptyListIsZero() {
        val at = AlcoholRemaining.forDrinks(prefs, emptyList(), t0)
        assertEquals(0.0, at.alcoholGrams, 1e-9)
        assertEquals(t0, at.time)
    }
}
