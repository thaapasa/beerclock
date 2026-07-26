package fi.tuska.beerclock.screens.history

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import fi.tuska.beerclock.bac.BacStatus
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkActions
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.drinks.displayedForDay
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.settings.GlobalUserPreferences
import fi.tuska.beerclock.ui.components.BacStatusViewModel
import fi.tuska.beerclock.ui.components.DateView
import fi.tuska.beerclock.ui.components.GaugeValueWithHelp
import fi.tuska.beerclock.ui.composables.SnackbarViewModel
import fi.tuska.beerclock.ui.composables.launch
import fi.tuska.beerclock.util.DataState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private val logger = getLogger("HistoryViewModel")

class HistoryViewModel(
    atDate: LocalDate?,
    initialDailyGaugeValue: Double = 0.0,
    initialWeeklyGaugeValue: Double = 0.0,
    initialBacGaugeValue: Double = 0.0,
    private val times: DrinkTimeService = koinGet(),
    private val prefs: GlobalUserPreferences = koinGet(),
    private val drinkService: DrinkService = koinGet(),
    private val drinkActions: DrinkActions = koinGet(),
) :
    SnackbarViewModel(),
    BacStatusViewModel {

    fun deleteDrink(drink: DrinkRecordInfo) {
        launch {
            drinkActions.deleteDrink(drink)
        }
    }
    private val strings get() = Strings.get()

    val date = atDate ?: times.currentDrinkDay()
    private val dayStart = times.dayStartTime(date)

    /**
     * Drinks of the shown day plus the previous day, so the BAC graph can be
     * seeded with the carryover alcohol (1-day tolerance).
     */
    private val bacRangeDrinks: StateFlow<DataState<List<DrinkRecordInfo>>> =
        drinkService.flowDrinksForBacRange(date).map { DataState.Success(it) }
            .stateIn(
                scope = viewModelScope,
                initialValue = DataState.Initial,
                started = SharingStarted.WhileSubscribed(5_000)
            )

    /** Displayed drinks of the day, newest first. */
    val drinks: StateFlow<DataState<List<DrinkRecordInfo>>> =
        bacRangeDrinks.map { state ->
            state.map { list -> list.displayedForDay(dayStart) }
        }.stateIn(
            scope = viewModelScope,
            initialValue = DataState.Initial,
            started = SharingStarted.WhileSubscribed(5_000)
        )

    /** BAC status seeded with the previous day's carryover. Null until loaded. */
    val bacStatus: StateFlow<BacStatus?> =
        bacRangeDrinks.map { it.mapOr({ list -> BacStatus(list, date) }, null) }
            .stateIn(
                scope = viewModelScope,
                initialValue = null,
                started = SharingStarted.WhileSubscribed(5_000)
            )

    val weeklyUnits: StateFlow<Double> = drinkService.flowUnitsForWeek(date, prefs.prefs).stateIn(
        scope = viewModelScope,
        initialValue = initialWeeklyGaugeValue,
        started = SharingStarted.WhileSubscribed(5_000)
    )

    private val bacGauge =
        GaugeValueWithHelp(
            initialBacGaugeValue,
            icon = { Text(text = "‰", color = it) },
            maxValue = prefs.prefs.maxBac,
            helpText = strings.help.maxBacGauge,
        )
    private val dailyUnitsGauge =
        GaugeValueWithHelp(
            initialDailyGaugeValue,
            appIcon = AppIcon.DRINK,
            maxValue = prefs.prefs.maxDailyUnits,
            helpText = strings.help.dailyUnitsGauge,
        )
    private val weeklyUnitsGauge =
        GaugeValueWithHelp(
            initialWeeklyGaugeValue,
            appIcon = AppIcon.CALENDAR_WEEK,
            maxValue = prefs.prefs.maxWeeklyUnits,
            helpText = strings.help.weeklyUnitsGauge,
        )

    override val gauges = listOf(bacGauge, dailyUnitsGauge, weeklyUnitsGauge)

    init {
        logger.info("Initialize HistoryViewModel for $date")
        launch {
            weeklyUnits.collect {
                weeklyUnitsGauge.setValue(it, prefs.prefs.maxWeeklyUnits)
            }
        }
        launch {
            drinks.collect { drinks ->
                dailyUnitsGauge.setValue(
                    drinks.mapOr({ list -> list.sumOf { it.units(prefs.prefs) } }, initialDailyGaugeValue),
                    prefs.prefs.maxDailyUnits
                )
            }
        }
        launch {
            bacStatus.collect { status ->
                status?.let { bacGauge.setValue(it.maxBac(), prefs.prefs.maxBac) }
            }
        }
    }

    @Composable
    override fun Content() {
        DateView(date, modifier = Modifier.padding(16.dp))
    }

    /**
     * Destination showing the given day, seeded with the current gauge values
     * so the gauges don't flash empty. Navigation itself is done by the
     * screen (ARCH-08b).
     */
    fun destinationForDay(date: LocalDate) = Destination.History(
        date,
        initialDailyGaugeValue = dailyUnitsGauge.value,
        initialWeeklyGaugeValue = weeklyUnitsGauge.value,
        initialBacGaugeValue = bacGauge.value,
    )

    fun nextDayDestination() = destinationForDay(date.plus(1, DateTimeUnit.DAY))
    fun prevDayDestination() = destinationForDay(date.minus(1, DateTimeUnit.DAY))
}
