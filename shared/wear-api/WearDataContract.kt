package fi.tuska.beerclock.wear

/**
 * The data-layer contract between the phone app and the Wear OS companion.
 * Compiled into both apps from shared/wear-api — keep this file free of any
 * imports beyond the Kotlin stdlib.
 */
object WearDataContract {
    /** Data item path for the current BAC status. */
    const val PATH_CURRENT_BAC = "/current-bac"

    const val KEY_LOCALE = "locale"
    const val KEY_TIME = "time"
    const val KEY_DAILY_UNITS = "dailyUnits"
    const val KEY_MAX_DAILY_UNITS = "maxDailyUnits"
    const val KEY_DAY_END_TIME = "dayEndTime"
    const val KEY_ALCOHOL_GRAMS = "alcoholGrams"
    const val KEY_VOLUME_OF_DISTRIBUTION = "volumeOfDistribution"
    const val KEY_MAX_BAC = "maxBac"

    /** Gauge maxima shown on the watch before any status has arrived. */
    const val DEFAULT_MAX_BAC = 1.5
    const val DEFAULT_MAX_DAILY_UNITS = 7.0

    /** Fallback volume of distribution if a status item is missing the value. */
    const val DEFAULT_VOLUME_OF_DISTRIBUTION = 50.0
}
