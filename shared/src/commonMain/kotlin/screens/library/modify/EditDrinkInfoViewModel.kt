package fi.tuska.beerclock.screens.library.modify

import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.drinks.DrinkEditorViewModel
import fi.tuska.beerclock.screens.library.LibraryEditResult
import fi.tuska.beerclock.screens.library.LibraryEditResults

private val logger = getLogger("NewDrinkScreen")

class EditDrinkInfoViewModel(
    val drink: DrinkInfo,
    private val requester: String,
    private val editResults: LibraryEditResults = koinGet(),
) : DrinkEditorViewModel() {

    init {
        setValues(drink)
    }

    fun saveDrink(onDone: () -> Unit) {
        savingAction {
            val modifiedDrink = toSaveDetails()
            logger.info("Updating drink info ${drink.id} to database: $modifiedDrink")
            val updated = drinkService.updateDrinkInfo(drink.id, modifiedDrink)
            editResults.post(LibraryEditResult.Updated(requester, updated))
            onDone()
        }
    }
}
