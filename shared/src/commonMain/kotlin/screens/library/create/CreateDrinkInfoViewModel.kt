package fi.tuska.beerclock.screens.library.create

import fi.tuska.beerclock.drinks.BasicDrinkInfo
import fi.tuska.beerclock.events.DrinkInfoAddedEvent
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.drinks.DrinkEditorViewModel

private val logger = getLogger("NewDrinkScreen")

class CreateDrinkInfoViewModel(proto: BasicDrinkInfo? = null) : DrinkEditorViewModel() {

    init {
        proto?.let { setValues(it) }
    }

    fun saveDrink(onDone: () -> Unit) {
        savingAction {
            val newDrink = toSaveDetails()
            logger.info("Adding new drink info to database: $newDrink")
            val created = drinkService.insertDrinkInfo(newDrink)
            eventBus.post(DrinkInfoAddedEvent(created))
            onDone()
        }
    }
}
