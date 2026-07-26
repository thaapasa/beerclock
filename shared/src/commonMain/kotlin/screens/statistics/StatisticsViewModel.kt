package fi.tuska.beerclock.screens.statistics

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.drinks.DrinkUnitInfo
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.settings.GlobalUserPreferences
import androidx.lifecycle.ViewModel
import fi.tuska.beerclock.util.DataState
import fi.tuska.beerclock.util.TimeInterval
import fi.tuska.beerclock.util.toList
import fi.tuska.beerclock.ui.composables.launch
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate

private val logger = getLogger("StatisticsViewModel")

class StatisticsViewModel(
    requestedPeriod: StatisticsPeriod?,
    private val previousData: StatisticsData? = null,
    val times: DrinkTimeService = koinGet(),
    val drinkService: DrinkService = koinGet(),
    private val prefs: GlobalUserPreferences = koinGet(),
) : ViewModel() {
    val period = requestedPeriod ?: StatisticsWeek(times.currentDrinkDay())

    init {
        logger.info("Loading statistics for $period: reference: ${period.date}, interval ${period.range}")
    }

    var statistics: DataState<StatisticsData> by mutableStateOf(DataState.Loading)

    fun displayStatistics() = statistics.valueOrNull() ?: previousData

    init {
        // Reactive: any drink record write re-emits, so even the app-lifetime
        // tab-root instance stays current (it used to load once and go stale)
        launch {
            combine(
                drinkService.flowStatisticsByCategory(period, prefs.prefs),
                drinkService.flowDrinkUnitsForPeriod(period, prefs.prefs),
            ) { stats, drinks ->
                toStatisticsData(period, stats, drinks.byDates(period.range).toList(), prefs.prefs)
            }.collect {
                statistics = DataState.Success(it)
            }
        }
    }

    fun asYear() = period.toYear()
    fun asMonth() = period.toMonth()
    fun asWeek() = period.toWeek()

    /**
     * Destination showing the given period, seeded with the currently loaded
     * data so the graph doesn't flash empty. Navigation itself is done by
     * the screen (ARCH-08b).
     */
    fun destinationFor(period: StatisticsPeriod) =
        Destination.Statistics(period, previousData = statistics.valueOrNull())

    fun prevDestination() = destinationFor(period.prev())
    fun nextDestination() = destinationFor(period.next())

    private fun List<DrinkUnitInfo>.byDates(interval: TimeInterval): Map<LocalDate, Double> {
        val range = times.currentDrinkDay(interval.start)..<times.currentDrinkDay(interval.end)
        val days = range.toList()
        val res = mutableMapOf(*days.map { it to 0.0 }.toTypedArray())
        this.forEach {
            val date = times.currentDrinkDay(it.time)
            res[date] = (res[date] ?: 0.0) + it.units
        }
        return res.toMap()
    }

}
