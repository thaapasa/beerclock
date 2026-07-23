package fi.tuska.beerclock.bac

import fi.tuska.beerclock.bac.AlcoholAtTime.Companion.interpolateFromList
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.settings.GlobalUserPreferences
import kotlinx.datetime.LocalDate
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class BacStatus(sortedInputDrinks: List<DrinkRecordInfo>, drinkDay: LocalDate) : KoinComponent {

    private val times = DrinkTimeService()
    private val dayStart = times.dayStartTime(drinkDay)
    // Snapshot of the preferences this status was calculated with
    private val prefs = get<GlobalUserPreferences>().prefs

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
