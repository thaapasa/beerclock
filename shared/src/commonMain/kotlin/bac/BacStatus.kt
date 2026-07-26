package fi.tuska.beerclock.bac

import fi.tuska.beerclock.bac.AlcoholAtTime.Companion.interpolateFromList
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.settings.GlobalUserPreferences
import fi.tuska.beerclock.settings.UserPreferences
import kotlinx.datetime.LocalDate
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class BacStatus(
    sortedInputDrinks: List<DrinkRecordInfo>,
    drinkDay: LocalDate,
    private val times: DrinkTimeService = koinGet(),
    // Snapshot of the preferences this status was calculated with
    private val prefs: UserPreferences = koinGet<GlobalUserPreferences>().prefs,
) {

    private val dayStart = times.dayStartTime(drinkDay)

    fun drivingLimitBac() = prefs.drivingLimitBac

    /**
     * List of the different BAC levels at different points during the day, measured in
     * grams of unburned alcohol in your body.
     * Includes events at the start and end of the day, recording the states there.
     */
    private val instantEvents: List<AlcoholAtTime>
    val graphData: BacGraphData

    fun atTime(time: Instant) =
        interpolateFromList(instantEvents, time, prefs.alcoholBurnOffRate)

    /**
     * Peak BAC (‰) during the drinking day, including carryover from the
     * previous day (instant-absorption model, same as the home BAC gauge).
     */
    fun maxBac(): Double = instantEvents.maxOfOrNull {
        BacFormulas.bloodAlcoholConcentration(it.alcoholGrams, prefs)
    } ?: 0.0

    fun timeWhenBacAt(bacLevel: Double, now: Instant = Clock.System.now()): Instant {
        val status = atTime(now)
        val targetGrams = BacFormulas.alcoholGramsWhenBacIs(bacLevel, prefs)
        if (status.alcoholGrams < targetGrams) {
            return now
        }
        val needToBurnGrams = status.alcoholGrams - targetGrams
        val timeToBurn =
            BacFormulas.timeToBurnAlcohol(needToBurnGrams, prefs.alcoholBurnOffRate)
        return now + timeToBurn
    }

    init {
        val (before, today) = sortedInputDrinks.partition { it.time < dayStart }
        val alcoholAtDayStart = AlcoholRemaining.forDrinks(prefs, before, dayStart)
        // Day end comes from DrinkTimeService so DST days (23/25 h) keep the
        // series and the DB queries covering the same range (BUG-07)
        val dayEnd = times.dayEndTime(drinkDay)
        instantEvents = InstantBacCalculator.calculate(prefs, alcoholAtDayStart, today, dayEnd)
        val estimatedEvents =
            AbsorbEstimatingBacCalculator.calculate(prefs, alcoholAtDayStart, today, dayEnd)
        graphData = BacGraphData.smoothed(estimatedEvents, 3.minutes)
    }

}
