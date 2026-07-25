package fi.tuska.beerclock.drinks

import fi.tuska.beerclock.bac.AlcoholAtTime
import fi.tuska.beerclock.bac.InstantBacCalculator
import fi.tuska.beerclock.settings.UserPreferences
import fi.tuska.beerclock.testutil.startTestKoin
import fi.tuska.beerclock.testutil.stopTestKoin
import fi.tuska.beerclock.util.TimeInterval
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import java.util.Locale
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * DrinkTimeService reads the system time zone and (via getFirstDayOfWeek) the
 * system locale, so both are pinned to Finland for the duration of each test.
 * Default prefs: drinking day starts at 04:00.
 */
class DrinkTimeServiceTest {

    private lateinit var originalTz: TimeZone
    private lateinit var originalLocale: Locale

    @BeforeTest
    fun setup() {
        originalTz = TimeZone.getDefault()
        originalLocale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Helsinki"))
        Locale.setDefault(Locale.forLanguageTag("fi-FI"))
        startTestKoin()
    }

    @AfterTest
    fun teardown() {
        stopTestKoin()
        TimeZone.setDefault(originalTz)
        Locale.setDefault(originalLocale)
    }

    @Test
    fun drinkDayBoundaryFollowsStartOfDay() {
        val service = DrinkTimeService()
        // 02:00 local on July 2 = 23:00 UTC July 1; before the 04:00 boundary
        val night = Instant.parse("2026-07-01T23:00:00Z")
        assertEquals(LocalDate(2026, 7, 1), service.currentDrinkDay(night))
        // 05:00 local is past the boundary
        val morning = Instant.parse("2026-07-02T02:00:00Z")
        assertEquals(LocalDate(2026, 7, 2), service.currentDrinkDay(morning))
    }

    @Test
    fun dayRangeIsClosedOpen() {
        val service = DrinkTimeService()
        val day = LocalDate(2026, 7, 1)
        assertEquals(service.dayEndTime(day), service.dayStartTime(LocalDate(2026, 7, 2)))
        assertEquals(24.hours, service.dayEndTime(day) - service.dayStartTime(day))
    }

    @Test
    fun dstDaysAreNot24Hours() {
        val service = DrinkTimeService()
        // Finland leaves DST on 2025-10-26 at 04:00 EEST (clocks back to 03:00).
        // With the drinking day starting at 04:00, the repeated hour lands in the
        // drinking day of Oct 25, which is therefore 25 h long.
        val longDay = LocalDate(2025, 10, 25)
        assertEquals(25.hours, service.dayEndTime(longDay) - service.dayStartTime(longDay))
        // DST starts 2025-03-30 at 03:00 EET (clocks forward to 04:00); the
        // skipped hour makes the drinking day of Mar 29 23 h long.
        val shortDay = LocalDate(2025, 3, 29)
        assertEquals(23.hours, service.dayEndTime(shortDay) - service.dayStartTime(shortDay))
    }

    @Test
    fun drinkTimeRoundTrips() {
        val service = DrinkTimeService()
        val day = LocalDate(2026, 7, 1)
        // Early-morning time belongs to the given drinking day but the next real date
        val night = service.drinkTimeToInstant(day, LocalTime(2, 30))
        assertEquals(day to LocalTime(2, 30), service.instantToDrinkTime(night))
        val evening = service.drinkTimeToInstant(day, LocalTime(21, 0))
        assertEquals(day to LocalTime(21, 0), service.instantToDrinkTime(evening))
    }

    @Test
    fun weekStartsOnMondayInFinland() {
        val service = DrinkTimeService()
        // 2026-01-01 is a Thursday; week starts Monday 2025-12-29
        val start = service.firstDayOfCurrentWeek(LocalDate(2026, 1, 1))
        assertEquals(LocalDate(2025, 12, 29), start)
        val range = service.currentWeekRange(LocalDate(2026, 1, 1))
        assertEquals(service.dayStartTime(LocalDate(2025, 12, 29)), range.start)
        assertEquals(service.dayStartTime(LocalDate(2026, 1, 5)), range.end)
    }

    @Test
    fun lengthInDaysCountsDrinkingDays() {
        val service = DrinkTimeService()
        val interval = service.intervalOfDays(LocalDate(2025, 7, 1), LocalDate(2025, 7, 8))
        assertEquals(7, service.lengthInDays(interval, historicalDates = false))
        // Fully in the past, so the historical clamp changes nothing
        assertEquals(7, service.lengthInDays(interval, historicalDates = true))
    }

    @Test
    fun lengthInDaysUsesDrinkingDayBoundaries() {
        val service = DrinkTimeService()
        // 02:00 local is before the 04:00 day start, so both endpoints map to
        // the previous drinking day: Jul 1 .. Jul 5 -> 4 days
        val interval = TimeInterval(
            start = Instant.parse("2025-07-01T23:00:00Z"),
            end = Instant.parse("2025-07-05T23:00:00Z"),
        )
        assertEquals(4, service.lengthInDays(interval, historicalDates = false))
    }

    @Test
    fun lengthInDaysClampsFutureDays() {
        val service = DrinkTimeService()
        val today = service.currentDrinkDay()
        val future = service.intervalOfDays(
            today.plus(1, DateTimeUnit.DAY), today.plus(5, DateTimeUnit.DAY)
        )
        assertEquals(0, service.lengthInDays(future, historicalDates = true))
        assertEquals(4, service.lengthInDays(future, historicalDates = false))

        val spanning = service.intervalOfDays(
            today.minus(3, DateTimeUnit.DAY), today.plus(3, DateTimeUnit.DAY)
        )
        assertEquals(3, service.lengthInDays(spanning, historicalDates = true))
        assertEquals(6, service.lengthInDays(spanning, historicalDates = false))
    }

    @Test
    fun bacSeriesCoversWholeDstDay() {
        // BUG-07: calculators no longer assume 24-hour days; the day end is
        // supplied by DrinkTimeService, so a 25-hour DST day is fully covered
        val service = DrinkTimeService()
        val longDay = LocalDate(2025, 10, 25)
        val dayStart = service.dayStartTime(longDay)
        val dayEnd = service.dayEndTime(longDay)
        assertEquals(25.hours, dayEnd - dayStart)
        val series = InstantBacCalculator.calculate(
            UserPreferences(), AlcoholAtTime(dayStart, 10.0), emptyList(), dayEnd
        )
        assertEquals(dayEnd, series.last().time)
    }
}
