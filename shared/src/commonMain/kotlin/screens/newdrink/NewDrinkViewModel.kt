package fi.tuska.beerclock.screens.newdrink

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import cafe.adriel.voyager.core.screen.Screen
import androidx.lifecycle.viewModelScope
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.BasicDrinkInfo
import fi.tuska.beerclock.drinks.DrinkDetailsFromEditor
import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.drinks.drinkDef
import fi.tuska.beerclock.events.DrinkRecordAddedEvent
import fi.tuska.beerclock.events.EventBus
import fi.tuska.beerclock.events.EventObserver
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.drinks.create.AddDrinkScreen
import fi.tuska.beerclock.screens.library.DrinkLibraryViewModel
import fi.tuska.beerclock.ui.composables.SnackbarViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import fi.tuska.beerclock.ui.composables.launch
import kotlinx.datetime.LocalDate

private val logger = getLogger("NewDrinkViewModel")

data class NewDrinkSearchResult(val drinks: List<BasicDrinkInfo>, val showEmptyWarning: Boolean)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class NewDrinkViewModel(
    private val date: LocalDate?,
    searchString: String? = null,
    // Navigation is a UI concern: the screen supplies these (ARCH-08b)
    private val openScreen: (screen: Screen) -> Unit,
    private val closeScreen: () -> Unit,
    private val drinks: DrinkService = koinGet(),
    private val eventBus: EventBus = koinGet(),
    private val updateSearch: (query: String) -> Unit,
) : SnackbarViewModel(SnackbarHostState()) {
    private val libraryVm = DrinkLibraryViewModel(openScreen, snackbar = snackbar)

    override fun onDispose() {
        super.onDispose()
        libraryVm.onDispose()
    }

    init {
        // Navigate back when a new drink is successfully recorded
        EventObserver(viewModelScope).observeEventsOfType<DrinkRecordAddedEvent> {
            closeScreen()
        }
    }

    var searchQuery by mutableStateOf(searchString ?: "")
    private val strings get() = Strings.get()
    var active by mutableStateOf(true)
        private set

    fun toggleActive(state: Boolean) {
        this.active = state
        if (!state) {
            closeScreen()
        }
    }

    val searchResults: StateFlow<NewDrinkSearchResult> =
        snapshotFlow { searchQuery }
            // Do not debounce for empty string to get latest drinks list ASAP
            .debounce { if (it.isEmpty()) 0 else 300 }
            .flatMapLatest {
                when {
                    it.isNotBlank() -> flowMatchingDrinks(it)
                    else -> flowLatestDrinks()
                }
            }.stateIn(
                scope = viewModelScope,
                initialValue = NewDrinkSearchResult(emptyList(), false),
                started = SharingStarted.WhileSubscribed(5_000)
            )

    fun newDrinkHeaderInfo(): TextListInfo {
        return if (searchQuery.isNotBlank()) TextListInfo(
            "add-new-title",
            strings.newdrink.addNewDrink(searchQuery),
            icon = AppIcon.ADD_CIRCLE,
            onClick = { editDrink(drinkDef(name = searchQuery)) }
        )
        else TextListInfo(
            "latest-title",
            strings.newdrink.latestDrinksTitle,
            icon = AppIcon.ADD_CIRCLE,
            onClick = { selectDrink(null) }
        )
    }

    fun deleteDrinkInfo(drink: DrinkInfo) {
        libraryVm.deleteDrink(drink)
    }

    fun modifyDrinkInfo(drink: DrinkInfo) {
        updateSearch(searchQuery)
        libraryVm.editDrink(drink)
    }

    @Composable
    fun DrinkInfoDialog() {
        libraryVm.InfoDialog()
    }

    fun selectDrink(drink: BasicDrinkInfo?) {
        if (drink == null) {
            editDrink(null)
            return
        } else {
            drinkDrink(drink)
        }
    }

    fun editDrink(drink: BasicDrinkInfo?) {
        logger.info("Opening for editing: $drink")
        updateSearch(searchQuery)
        openScreen(AddDrinkScreen(date, proto = drink))
    }

    private fun drinkDrink(drink: BasicDrinkInfo) {
        launch {
            logger.info("Drinking drink: $drink")
            val d = drinks.insertDrink(DrinkDetailsFromEditor.fromBasicInfo(drink, date))
            eventBus.post(DrinkRecordAddedEvent(d))
            closeScreen()
        }
    }

    private fun flowMatchingDrinks(drinkName: String): Flow<NewDrinkSearchResult> =
        drinks.flowMatchingDrinksByName(drinkName, 10).map { matching ->

            if (matching.isEmpty()) {
                if (!drinks.libraryHasDrinks()) {
                    return@map NewDrinkSearchResult(listOf(), true)
                }
            }
            return@map NewDrinkSearchResult(matching, false)
        }


    fun emptyListWarningInfo() = TextListInfo(
        "empty-library-note",
        strings.newdrink.emptyLibraryTitle,
        description = strings.newdrink.emptyLibraryDescription,
        icon = AppIcon.DRINK,
        onClick = this::addExampleDrinks
    )


    private fun addExampleDrinks() {
        launch {
            drinks.addExampleDrinks()
        }
    }

    private fun flowLatestDrinks() = flow {
        val latest = drinks.getLatestDrinks(15)
        emit(NewDrinkSearchResult(latest, false))
    }

}
