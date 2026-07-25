package fi.tuska.beerclock.screens.library.modify

import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.events.DrinkInfoUpdatedEvent
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.drinks.DrinkEditorViewModel

private val logger = getLogger("NewDrinkScreen")

class EditDrinkInfoViewModel(val drink: DrinkInfo) : DrinkEditorViewModel() {

    init {
        setValues(drink)
    }

    fun saveDrink(onDone: () -> Unit) {
        savingAction {
            val modifiedDrink = toSaveDetails()
            logger.info("Updating drink info ${drink.id} to database: $modifiedDrink")
            val updated = drinkService.updateDrinkInfo(drink.id, modifiedDrink)
            eventBus.post(DrinkInfoUpdatedEvent(updated))
            onDone()
        }
    }
}
