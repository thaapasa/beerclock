package fi.tuska.beerclock.wear

import fi.tuska.beerclock.bac.BacStatus
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.settings.GlobalUserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlin.time.Clock

private val logger = getLogger("WearSync")

class WearSyncService(
    private val times: DrinkTimeService = koinGet(),
    private val prefs: GlobalUserPreferences = koinGet(),
    private val appScope: CoroutineScope = koinGet(),
    // Lazy: DrinkService and WearSyncService reference each other; the drink
    // service is only needed when a sync actually runs
    drinkService: Lazy<DrinkService> = lazy { koinGet() },
) {
    private val drinkService: DrinkService by drinkService

    suspend fun getCurrentBacStatus(preloadedDrinks: List<DrinkRecordInfo>?): CurrentBacStatus {
        val today = times.currentDrinkDay()
        val dayStart = times.dayStartTime(today)
        val drinks = preloadedDrinks ?: drinkService.getDrinksForHomeScreen(today)
        val bacStatus = BacStatus(drinks, today)
        val dailyUnits = drinks.filter { it.time >= dayStart }.sumOf { it.units(prefs.prefs) }
        val now = Clock.System.now()
        return CurrentBacStatus(
            locale = prefs.prefs.locale?.locale,
            time = now,
            dailyUnits = dailyUnits,
            dayEndTime = times.dayEndTime(today),
            maxDailyUnits = prefs.prefs.maxDailyUnits,
            alcoholGrams = bacStatus.atTime(now).alcoholGrams,
            volumeOfDistribution = prefs.prefs.volumeOfDistribution,
            maxBac = prefs.prefs.maxBac
        )
    }

    suspend fun sendStatusToWatch(preloadedDrinks: List<DrinkRecordInfo>? = null) {
        if (!isWatchSupported()) {
            logger.debug("Watch not supported, skipping status sync")
            return
        }
        val status = getCurrentBacStatus(preloadedDrinks)
        sendCurrentBacStatusToWatch(status)
    }

    /**
     * Fire-and-forget push of the current status to the watch, run in the
     * application scope so it survives the screen that triggered it. Use from
     * places that change data the watch shows (settings, import) but have no
     * suitable long-lived scope (WEAR-02).
     */
    fun triggerSync() {
        appScope.launch(Dispatchers.IO) {
            try {
                sendStatusToWatch()
            } catch (e: Exception) {
                // Fire-and-forget: a failed sync must never crash the app
                logger.error("Wear sync failed: $e")
            }
        }
    }
}
