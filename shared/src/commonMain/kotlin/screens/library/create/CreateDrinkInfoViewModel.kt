package fi.tuska.beerclock.screens.library.create

import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.BasicDrinkInfo
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.drinks.DrinkEditorViewModel
import fi.tuska.beerclock.screens.library.LibraryEditResult
import fi.tuska.beerclock.screens.library.LibraryEditResults

private val logger = getLogger("NewDrinkScreen")

class CreateDrinkInfoViewModel(
    private val requester: String,
    proto: BasicDrinkInfo? = null,
    private val editResults: LibraryEditResults = koinGet(),
) : DrinkEditorViewModel() {

    init {
        proto?.let { setValues(it) }
    }

    fun saveDrink(onDone: () -> Unit) {
        savingAction {
            val newDrink = toSaveDetails()
            logger.info("Adding new drink info to database: $newDrink")
            val created = drinkService.insertDrinkInfo(newDrink)
            editResults.post(LibraryEditResult.Added(requester, created))
            onDone()
        }
    }
}
