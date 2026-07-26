package fi.tuska.beerclock.bac

import fi.tuska.beerclock.drinks.BasicDrinkInfo
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.images.DrinkImage
import fi.tuska.beerclock.testutil.startTestKoin
import fi.tuska.beerclock.testutil.stopTestKoin
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * BacStatus is the app-facing seam and still resolves prefs and the time zone
 * via Koin, so these run with the test bootstrap. Times are fixed UTC instants
 * well inside the drinking day regardless of the host time zone.
 */
class BacStatusTest {

    // 2026-07-01 18:00 UTC is inside drinking day 2026-07-01 in any time zone
    // reasonably close to UTC; the JVM test runs in the host zone, so pick the
    // day from the service itself to stay robust.
    private val drinkTime = Instant.parse("2026-07-01T18:00:00Z")

    @BeforeTest
    fun setup() {
        startTestKoin()
    }

    @AfterTest
    fun teardown() {
        stopTestKoin()
    }

    private fun drink(at: Instant, cl: Double = 33.0, abv: Double = 4.6) = DrinkRecordInfo(
        id = 1,
        time = at,
        info = BasicDrinkInfo(
            key = "test-1",
            name = "Test Lager",
            quantityCl = cl,
            abvPercentage = abv,
            image = DrinkImage.GENERIC_DRINK,
        ),
    )

    private fun statusFor(vararg drinks: DrinkRecordInfo): BacStatus {
        val day = fi.tuska.beerclock.drinks.DrinkTimeService().currentDrinkDay(drinkTime)
        return BacStatus(drinks.toList(), day)
    }

    @Test
    fun bacRightAfterDrinkMatchesFormula() {
        val status = statusFor(drink(drinkTime))
        // One 33 cl 4.6% beer = 11.977 g; instant model has it all at drinkTime
        assertEquals(11.977, status.atTime(drinkTime).alcoholGrams, 0.001)
        // One hour later, 7.455 g burned
        assertEquals(11.977 - 7.455, status.atTime(drinkTime + 1.hours).alcoholGrams, 0.001)
    }

    @Test
    fun timeWhenSoberFollowsBurnOffRate(): Unit {
        val status = statusFor(drink(drinkTime))
        val soberAt = status.timeWhenBacAt(0.0, now = drinkTime)
        val expected = drinkTime + BacFormulas.timeToBurnAlcohol(11.977, 7.455)
        val diffSeconds = (soberAt - expected).inWholeSeconds
        assertTrue(diffSeconds in -2..2, "sober time off by $diffSeconds s")
    }

    @Test
    fun timeWhenBacAtIsNowWhenAlreadyBelowTarget() {
        val status = statusFor()
        assertEquals(drinkTime, status.timeWhenBacAt(0.5, now = drinkTime))
    }

    @Test
    fun maxBacIsZeroForEmptyDay() {
        assertEquals(0.0, statusFor().maxBac())
    }

    @Test
    fun maxBacMatchesSingleDrinkPeak() {
        val status = statusFor(drink(drinkTime))
        // One 33 cl 4.6% beer = 11.977 g = 0.241 ‰ for the default prefs
        assertEquals(0.241, status.maxBac(), 0.001)
    }

    @Test
    fun maxBacIncludesCarryoverFromPreviousDay() {
        val times = fi.tuska.beerclock.drinks.DrinkTimeService()
        val dayStart = times.dayStartTime(times.currentDrinkDay(drinkTime))
        // A large drink well before the day starts; enough alcohol remains
        // unburned at day start to show up as carryover
        val status = statusFor(drink(dayStart - 2.hours, cl = 100.0, abv = 40.0))
        assertTrue(status.maxBac() > 0.0, "carryover should yield a nonzero peak")
        // The drink itself is before this day, so it peaks at day start
        assertEquals(
            BacFormulas.bloodAlcoholConcentration(
                status.atTime(dayStart).alcoholGrams,
                fi.tuska.beerclock.settings.UserPreferences(),
            ),
            status.maxBac(),
            0.001,
        )
    }
}
