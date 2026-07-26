package fi.tuska.beerclock.screens.today

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fi.tuska.beerclock.bac.BacFormulas.bloodAlcoholConcentration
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
import fi.tuska.beerclock.settings.GlobalUserPreferences
import fi.tuska.beerclock.ui.components.BacStatusViewModel
import fi.tuska.beerclock.ui.components.DateView
import fi.tuska.beerclock.ui.components.GaugeValueWithHelp
import fi.tuska.beerclock.ui.composables.SnackbarViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.isActive
import fi.tuska.beerclock.ui.composables.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val logger = getLogger("HomeViewModel")

val pauseBetweenUpdates = 30.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val times: DrinkTimeService = koinGet(),
    private val prefs: GlobalUserPreferences = koinGet(),
    private val drinkService: DrinkService = koinGet(),
    private val drinkActions: DrinkActions = koinGet(),
) : SnackbarViewModel(),
    BacStatusViewModel {
    private val strings get() = Strings.get()

    private val bacGauge =
        GaugeValueWithHelp(
            icon = { Text(text = "‰", color = it) },
            maxValue = prefs.prefs.maxBac,
            helpText = strings.help.bacStatusGauge,
        )
    private val dailyUnitsGauge =
        GaugeValueWithHelp(
            appIcon = AppIcon.DRINK,
            maxValue = prefs.prefs.maxDailyUnits,
            helpText = strings.help.dailyUnitsGauge,
        )
    private val weeklyUnitsGauge =
        GaugeValueWithHelp(
            appIcon = AppIcon.CALENDAR_WEEK,
            maxValue = prefs.prefs.maxWeeklyUnits,
            helpText = strings.help.weeklyUnitsGauge,
        )
    override val gauges = listOf(bacGauge, dailyUnitsGauge, weeklyUnitsGauge)

    var drinkDay by mutableStateOf(times.currentDrinkDay())
        private set
    val drinks = mutableStateListOf<DrinkRecordInfo>()
    var bacStatus by mutableStateOf(BacStatus(drinks, drinkDay))
        private set
    var now by mutableStateOf(Clock.System.now())
    var isYesterday by mutableStateOf(times.toLocalDateTime(now).time < prefs.prefs.startOfDay)
        private set

    init {
        observeTodaysDrinks()
        updateBacContinuously()
    }

    fun deleteDrink(drink: DrinkRecordInfo) {
        launch {
            drinkActions.deleteDrink(drink)
        }
    }

    fun canDrive(): Boolean = bacGauge.value < prefs.prefs.drivingLimitBac

    fun timeWhenSober(): Instant = bacStatus.timeWhenBacAt(0.0)

    @Composable
    override fun Content() {
        DateView(drinkDay, modifier = Modifier.padding(16.dp))
    }

    /**
     * Observe today's drinks reactively: any write to the drink records
     * (add, edit, delete, undo, import) re-emits here — no reload events
     * needed. Day rollover changes [drinkDay], which re-subscribes the
     * queries for the new day.
     */
    private fun observeTodaysDrinks() {
        launch {
            snapshotFlow { drinkDay }
                .flatMapLatest { day ->
                    combine(
                        drinkService.flowDrinksForBacRange(day),
                        drinkService.flowUnitsForWeek(day, prefs.prefs),
                    ) { newDrinks, weekUnits -> newDrinks to weekUnits }
                }
                .collect { (newDrinks, weekUnits) -> setDrinks(newDrinks, weekUnits) }
        }
    }

    private fun updateBacContinuously() {
        launch {
            while (isActive) {
                delay(timeMillis = pauseBetweenUpdates.inWholeMilliseconds)
                logger.info("Recalculating BAC")
                updateBacStatus()
            }
        }
    }

    private fun setDrinks(newDrinks: List<DrinkRecordInfo>, weekUnits: Double) {
        drinks.clear()
        val dayStart = times.dayStartTime(drinkDay)
        drinks.addAll(newDrinks.displayedForDay(dayStart))
        bacStatus = BacStatus(newDrinks, drinkDay)
        dailyUnitsGauge.setValue(drinks.sumOf { it.units(prefs.prefs) }, prefs.prefs.maxDailyUnits)
        weeklyUnitsGauge.setValue(weekUnits, prefs.prefs.maxWeeklyUnits)
        updateBacStatus()
    }

    private fun updateBacStatus() {
        now = Clock.System.now()
        isYesterday = times.toLocalDateTime(now).time < prefs.prefs.startOfDay
        bacGauge.setValue(
            bloodAlcoholConcentration(
                bacStatus.atTime(now).alcoholGrams,
                prefs.prefs
            ), prefs.prefs.maxBac
        )

        val today = times.currentDrinkDay()
        if (drinkDay != today) {
            logger.info("New drink day starts, switching to $today")
            drinkDay = today
        }
    }
}

