package fi.tuska.beerclock.screens.drinks.create

import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.BasicDrinkInfo
import fi.tuska.beerclock.drinks.DrinkActions
import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.images.DrinkImage
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.drinks.DrinkEditorViewModel
import kotlinx.datetime.LocalDate

private val logger = getLogger("NewDrinkScreen")

class NewDrinkViewModel(
    proto: BasicDrinkInfo?,
    date: LocalDate?,
    private val drinkActions: DrinkActions = koinGet(),
) : DrinkEditorViewModel() {

    val times = DrinkTimeService()

    init {
        setValues(proto ?: NewDrinkProto, times.defaultDrinkTime(date ?: times.currentDrinkDay()))
    }

    fun addDrink(onDone: () -> Unit) {
        savingAction {
            val newDrink = toSaveDetails()
            logger.info("Adding drink to database: $newDrink")
            drinkActions.addDrink(newDrink)
            onDone()
        }
    }
}

object NewDrinkProto : BasicDrinkInfo(
    key = "new-drink",
    name = "",
    quantityCl = 10.0,
    abvPercentage = 5.0,
    image = DrinkImage.GENERIC_DRINK,
    category = null,
)
