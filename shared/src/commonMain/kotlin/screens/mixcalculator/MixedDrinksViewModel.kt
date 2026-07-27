package fi.tuska.beerclock.screens.mixcalculator

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.drinks.mix.MixedDrink
import fi.tuska.beerclock.drinks.mix.MixedDrinkInfo
import fi.tuska.beerclock.drinks.mix.MixedDrinkOverview
import fi.tuska.beerclock.drinks.mix.MixedDrinksService
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.library.LibraryEditResult
import fi.tuska.beerclock.screens.library.LibraryEditResults
import fi.tuska.beerclock.ui.composables.SnackbarViewModel
import fi.tuska.beerclock.ui.composables.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlin.random.Random

private val logger = getLogger("MixedDrinksVM")

class MixedDrinksViewModel(
    private val mixService: MixedDrinksService = koinGet(),
    private val drinks: DrinkService = koinGet(),
    private val editResults: LibraryEditResults = koinGet(),
) : SnackbarViewModel() {

    var openedMix by mutableStateOf<MixedDrinkInfo?>(null)
        private set

    /** Marks this instance as the opener in the editor destinations it pushes. */
    private val requestToken = Random.nextLong().toString(16)

    init {
        // saveToLibrary defers the actual insert to the CreateDrinkInfo
        // editor; the result coming back here is how this screen learns the
        // save happened and shows the undo snackbar
        launch {
            editResults.consume(requestToken) { result ->
                if (result is LibraryEditResult.Added) {
                    showDrinkAdded(result.drink)
                }
            }
        }
    }

    val mixedDrinkResults: StateFlow<List<MixedDrinkOverview>> =
        mixService.flowMixedDrinks()
            .stateIn(
                scope = viewModelScope,
                initialValue = listOf(),
                started = SharingStarted.WhileSubscribed(5_000)
            )

    // Navigation is a UI concern: the open callback comes from the screen per
    // call, so this rotation-surviving ViewModel never holds a stale stack
    fun addNewMix(open: (Destination) -> Unit) {
        open(Destination.MixedDrinkEditor())
    }

    fun modifyMix(drinkMix: MixedDrinkInfo, open: (Destination) -> Unit) {
        val id = drinkMix.id ?: return
        launch {
            val mix = mixService.getDrinkMix(id)
            open(Destination.MixedDrinkEditor(mix))
        }
    }

    fun deleteMix(drinkMix: MixedDrinkInfo) {
        val mixId = drinkMix.id ?: return
        closeDialog()
        launch {
            val mix = mixService.getDrinkMix(mixId)
            mixService.deleteDrinkMix(mixId)
            showMixDeleted(mix)
        }
    }

    fun saveToLibrary(drinkMix: MixedDrinkInfo, open: (Destination) -> Unit) {
        val mixId = drinkMix.id ?: return
        closeDialog()
        launch {
            val mix = mixService.getDrinkMix(mixId)
            open(Destination.CreateDrinkInfo(requester = requestToken, proto = mix.asDrinkInfo()))
        }
    }

    fun showMix(drinkMix: MixedDrinkInfo) {
        openedMix = drinkMix
    }

    fun closeDialog() {
        openedMix = null
    }

    private fun showMixDeleted(mix: MixedDrink) {
        val strings = Strings.get()
        showWithAction(
            strings.mixedDrinks.drinkDeleted(mix),
            strings.cancel
        ) {
            val restored = mixService.insertDrinkMix(mix)
            logger.info("Restored $restored to db")
        }
    }

    private fun showDrinkAdded(drink: DrinkInfo) {
        val strings = Strings.get()
        showWithAction(
            strings.library.drinkAdded(drink),
            strings.remove
        ) {
            drinks.deleteDrinkInfoById(drink.id)
            logger.info("Deleted $drink from db")
        }
    }
}
