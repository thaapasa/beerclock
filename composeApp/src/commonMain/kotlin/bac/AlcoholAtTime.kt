package fi.tuska.beerclock.bac

import fi.tuska.beerclock.util.TimeInterval
import kotlin.time.Instant

/**
 * Records what the blood alcohol level was at a given time, as grams of alcohol
 * left for your liver to burn.
 */
data class AlcoholAtTime(val time: Instant, val alcoholGrams: Double) {

    fun interpolate(other: AlcoholAtTime, atTime: Instant): AlcoholAtTime {
        if (time > other.time) {
            return other.interpolate(this, atTime)
        }

        val toEvent = (atTime - this.time)
        val range = (other.time - this.time)
        val offset = toEvent / range

        val rangeDelta = other.alcoholGrams - this.alcoholGrams

        return AlcoholAtTime(atTime, this.alcoholGrams + offset * rangeDelta)
    }

    companion object {
        /**
         * Value at [time] from a time-ordered event series. Between events the
         * value is interpolated linearly. Before the first event the first
         * known value is reported; after the last event the value follows the
         * given burn-off rate (grams/hour, clamped at zero) — reporting 0
         * right after the series ends was BUG-08.
         */
        fun interpolateFromList(
            list: List<AlcoholAtTime>,
            time: Instant,
            burnOffGramsPerHour: Double = 0.0,
        ): AlcoholAtTime {
            if (list.isEmpty()) return AlcoholAtTime(time, 0.0)
            if (time <= list.first().time) return AlcoholAtTime(time, list.first().alcoholGrams)
            val last = list.last()
            if (time >= last.time) {
                val remaining = BacFormulas.burnOffAlcohol(
                    last.alcoholGrams, time - last.time, burnOffGramsPerHour
                )
                return AlcoholAtTime(time, remaining)
            }
            val futureIdx = list.indexOfFirst { it.time > time }
            return list[futureIdx - 1].interpolate(list[futureIdx], time)
        }

        fun timeRange(list: List<AlcoholAtTime>): TimeInterval {
            return TimeInterval(list.first().time, list.last().time)
        }
    }
}
