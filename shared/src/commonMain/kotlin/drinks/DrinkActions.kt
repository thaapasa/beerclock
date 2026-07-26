package fi.tuska.beerclock.drinks

import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.ui.composables.SnackbarService

private val logger = getLogger("DrinkActions")

/**
 * Records and deletes drink records and shows the undo snackbar for each
 * action. Data propagation needs no notifications: screens observe the drink
 * tables via SQLDelight flows, so the writes here (and their undos) refresh
 * every visible list. The undo snackbars are the part that cannot be derived
 * from data state — they need the record that was just acted on.
 */
class DrinkActions(
    private val drinkService: DrinkService = koinGet(),
    private val snackbar: SnackbarService = koinGet(),
) {

    suspend fun addDrink(drink: DrinkDetailsFromEditor): DrinkRecordInfo {
        val added = drinkService.insertDrink(drink)
        val strings = Strings.get()
        snackbar.showWithAction(strings.drink.drinkAdded(added), strings.remove) {
            drinkService.deleteDrinkById(added.id)
            logger.info("Removed drink ${added.id} via undo")
        }
        return added
    }

    suspend fun deleteDrink(drink: DrinkRecordInfo) {
        drinkService.deleteDrinkById(drink.id)
        val strings = Strings.get()
        snackbar.showWithAction(strings.drink.drinkDeleted(drink), strings.cancel) {
            val restored = drinkService.insertDrink(DrinkDetailsFromEditor.fromRecord(drink))
            logger.info("Restored $restored via undo")
        }
    }
}
