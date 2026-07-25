package fi.tuska.beerclock.bac

import fi.tuska.beerclock.bac.BacFormulas.absorptionSchedule
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.settings.UserPreferences
import fi.tuska.beerclock.util.inHours
import kotlin.math.max
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * How the alcohol of a recorded drink enters the bloodstream. The single
 * [BacCalculator] engine is parameterized by this (ARCH-06); previously there
 * were three near-identical calculator implementations that could silently
 * diverge.
 */
fun interface AbsorptionModel {
    fun absorb(alcoholGrams: Double, atTime: Instant): Absorption
}

class Absorption(val immediateGrams: Double, val schedules: List<AbsorptionSchedule>)

/** All alcohol is in the bloodstream the moment the drink is recorded. */
val InstantAbsorption = AbsorptionModel { grams, _ ->
    Absorption(immediateGrams = grams, schedules = emptyList())
}

/** Alcohol is absorbed gradually over an estimated schedule. */
val EstimatedAbsorption = AbsorptionModel { grams, atTime ->
    Absorption(
        immediateGrams = 0.0,
        schedules = if (grams > 0) listOf(absorptionSchedule(grams, atTime)) else emptyList(),
    )
}

/**
 * Calculates the amount of unburned alcohol in the body (in grams) over a
 * sequence of drinks, fed in ascending timestamp order via [update]. The
 * [model] decides how a drink's alcohol enters the bloodstream.
 *
 * Records the series of [AlcoholAtTime] events for graphing — including the
 * moment alcohol hits zero, so the graph shows the true zero point instead of
 * interpolating past it. Pass `recordEvents = false` when only the end state
 * matters.
 */
class BacCalculator(
    private val prefs: UserPreferences,
    initialTime: Instant,
    initialAlcoholGrams: Double,
    private val model: AbsorptionModel,
    private val recordEvents: Boolean = true,
) {

    private val events = mutableListOf(AlcoholAtTime(initialTime, initialAlcoholGrams))

    private var curTime: Instant = initialTime
    private var curAlcoholGrams: Double = initialAlcoholGrams
    private var absorptions = listOf<AbsorptionSchedule>()

    fun get(): AlcoholAtTime = AlcoholAtTime(curTime, curAlcoholGrams)
    fun list() = events.toList()

    /**
     * @return the current rate of how the alcohol content in the body changes,
     * expressed as grams/hour.
     */
    private fun currentAlcoholChangeRate(): Double {
        // in this context + means BAC is going up, so we need to negate the burnOffRate
        return -prefs.alcoholBurnOffRate + absorptions.sumOf { it.gramsPerHour }
    }

    private fun nextChangeFromSchedules(): Instant? =
        absorptions.minByOrNull { it.endTime }?.endTime

    private fun advance(toTime: Instant) {
        val rate = currentAlcoholChangeRate()
        val duration = toTime - curTime
        curAlcoholGrams = max(curAlcoholGrams + rate * duration.inHours(), 0.0)
        curTime = toTime
        record(curTime, curAlcoholGrams)
        // Drop schedules that are past
        absorptions = absorptions.filter { it.endTime > toTime }
    }

    tailrec fun update(newTime: Instant, addAlcoholGrams: Double = 0.0) {
        val changeTime = nextChangeFromSchedules()
        if (changeTime != null && changeTime < newTime) {
            advance(changeTime)
            return update(newTime, addAlcoholGrams)
        }
        val curRate = currentAlcoholChangeRate()
        if (curRate < 0 && curAlcoholGrams > 0) {
            // Record the moment alcohol hits zero as its own event, at exactly
            // zero (advancing there arithmetically would leave a float residual)
            val burnOffDuration = (curAlcoholGrams / -curRate).hours
            if (burnOffDuration < newTime - curTime) {
                val zeroTime = curTime + burnOffDuration
                curAlcoholGrams = 0.0
                curTime = zeroTime
                record(zeroTime, 0.0)
                absorptions = absorptions.filter { it.endTime > zeroTime }
            }
        }
        advance(newTime)
        val absorption = model.absorb(addAlcoholGrams, newTime)
        if (absorption.immediateGrams > 0) {
            curAlcoholGrams += absorption.immediateGrams
            record(newTime, curAlcoholGrams)
        }
        absorptions = absorptions + absorption.schedules
    }

    fun update(drink: DrinkRecordInfo) = update(drink.time, drink.alcoholGrams)

    private fun record(time: Instant, alcoholGrams: Double) {
        if (recordEvents) {
            events.add(AlcoholAtTime(time, max(alcoholGrams, 0.0)))
        }
    }

    companion object {
        fun calculate(
            prefs: UserPreferences,
            startOfDay: AlcoholAtTime,
            drinks: List<DrinkRecordInfo>,
            dayEnd: Instant,
            model: AbsorptionModel,
        ): List<AlcoholAtTime> {
            val calc = BacCalculator(prefs, startOfDay.time, startOfDay.alcoholGrams, model)
            drinks.forEach(calc::update)
            calc.update(dayEnd, 0.0)
            return calc.list()
        }
    }
}

/** [BacCalculator] with all alcohol in the bloodstream at drink time. */
object InstantBacCalculator {
    operator fun invoke(
        prefs: UserPreferences,
        initialTime: Instant,
        initialAlcoholGrams: Double,
    ) = BacCalculator(prefs, initialTime, initialAlcoholGrams, InstantAbsorption)

    fun calculate(
        prefs: UserPreferences,
        startOfDay: AlcoholAtTime,
        drinks: List<DrinkRecordInfo>,
        dayEnd: Instant,
    ): List<AlcoholAtTime> =
        BacCalculator.calculate(prefs, startOfDay, drinks, dayEnd, InstantAbsorption)
}

/** [BacCalculator] with alcohol absorbed gradually over an estimated schedule. */
object AbsorbEstimatingBacCalculator {
    operator fun invoke(
        prefs: UserPreferences,
        initialTime: Instant,
        initialAlcoholGrams: Double,
    ) = BacCalculator(prefs, initialTime, initialAlcoholGrams, EstimatedAbsorption)

    fun calculate(
        prefs: UserPreferences,
        startOfDay: AlcoholAtTime,
        drinks: List<DrinkRecordInfo>,
        dayEnd: Instant,
    ): List<AlcoholAtTime> =
        BacCalculator.calculate(prefs, startOfDay, drinks, dayEnd, EstimatedAbsorption)
}

/**
 * Calculates the amount of alcohol remaining in your body, in grams, without
 * recording graph events: instant absorption, end state only.
 */
object AlcoholRemaining {
    operator fun invoke(
        prefs: UserPreferences,
        initialTime: Instant,
        initialAlcoholGrams: Double,
    ) = BacCalculator(prefs, initialTime, initialAlcoholGrams, InstantAbsorption, recordEvents = false)

    /**
     * @return how much alcohol is remaining at the given time from the given list of drinks
     */
    fun forDrinks(
        prefs: UserPreferences,
        drinks: List<DrinkRecordInfo>,
        upToTime: Instant,
    ): AlcoholAtTime {
        if (drinks.isEmpty()) {
            return AlcoholAtTime(upToTime, 0.0)
        }
        val first = drinks.first()
        val calc = AlcoholRemaining(prefs, first.time, first.alcoholGrams)
        drinks.drop(1).forEach(calc::update)
        calc.update(upToTime)
        return calc.get()
    }
}
