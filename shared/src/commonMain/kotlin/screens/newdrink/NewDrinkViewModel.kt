package fi.tuska.beerclock.screens.newdrink

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.library.DrinkLibraryViewModel
import fi.tuska.beerclock.ui.composables.SnackbarViewModel
import fi.tuska.beerclock.ui.composables.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate

private val logger = getLogger("NewDrinkViewModel")

data class NewDrinkSearchResult(val drinks: List<BasicDrinkInfo>, val showEmptyWarning: Boolean)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class NewDrinkViewModel(
    private val date: LocalDate?,
    private val drinks: DrinkService = koinGet(),
    private val eventBus: EventBus = koinGet(),
) : SnackbarViewModel() {
    private val libraryVm = DrinkLibraryViewModel()

    override fun onCleared() {
        // The library ViewModel is a manually-constructed child, so no store
        // clears it; stop its coroutines with this ViewModel
        libraryVm.viewModelScope.cancel()
    }

    /**
     * Set when a drink record is added — from this screen's list or from the
     * add-drink editor pushed on top. The screen closes itself when it sees
     * this. Observed here rather than in the screen because the screen is not
     * composed while the editor is topmost: a composition-scoped collector
     * would miss the event, but this ViewModel lives as long as the entry is
     * on the back stack.
     */
    var drinkRecorded by mutableStateOf(false)
        private set

    init {
        EventObserver(viewModelScope).observeEventsOfType<DrinkRecordAddedEvent> {
            drinkRecorded = true
        }
    }

    var searchQuery by mutableStateOf("")
    private val strings get() = Strings.get()
    var active by mutableStateOf(true)
        private set

    fun toggleActive(state: Boolean) {
        this.active = state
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

    fun newDrinkHeaderInfo(open: (Destination) -> Unit): TextListInfo {
        return if (searchQuery.isNotBlank()) TextListInfo(
            "add-new-title",
            strings.newdrink.addNewDrink(searchQuery),
            icon = AppIcon.ADD_CIRCLE,
            onClick = { editDrink(drinkDef(name = searchQuery), open) }
        )
        else TextListInfo(
            "latest-title",
            strings.newdrink.latestDrinksTitle,
            icon = AppIcon.ADD_CIRCLE,
            onClick = { selectDrink(null, open) }
        )
    }

    fun deleteDrinkInfo(drink: DrinkInfo) {
        libraryVm.deleteDrink(drink)
    }

    fun modifyDrinkInfo(drink: DrinkInfo, open: (Destination) -> Unit) {
        libraryVm.editDrink(drink, open)
    }

    @Composable
    fun DrinkInfoDialog(open: (Destination) -> Unit) {
        libraryVm.InfoDialog(open)
    }

    // Navigation is a UI concern: the open callback comes from the screen per
    // call, so this rotation-surviving ViewModel never holds a stale stack
    fun selectDrink(drink: BasicDrinkInfo?, open: (Destination) -> Unit) {
        if (drink == null) {
            editDrink(null, open)
            return
        } else {
            drinkDrink(drink)
        }
    }

    fun editDrink(drink: BasicDrinkInfo?, open: (Destination) -> Unit) {
        logger.info("Opening for editing: $drink")
        open(Destination.AddDrink(date, proto = drink))
    }

    /** The screen closes itself when it sees the DrinkRecordAddedEvent. */
    private fun drinkDrink(drink: BasicDrinkInfo) {
        launch {
            logger.info("Drinking drink: $drink")
            val d = drinks.insertDrink(DrinkDetailsFromEditor.fromBasicInfo(drink, date))
            eventBus.post(DrinkRecordAddedEvent(d))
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
