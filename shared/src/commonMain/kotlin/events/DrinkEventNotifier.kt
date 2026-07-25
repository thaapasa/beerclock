package fi.tuska.beerclock.events

import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkDetailsFromEditor
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.ui.composables.SnackbarService
import kotlinx.coroutines.CoroutineScope

private val logger = getLogger("DrinkEventNotifier")

/**
 * Single app-level listener that turns drink events into snackbar
 * notifications with undo actions (ARCH-02). Previously every screen's
 * ViewModel observed the events and consume-flags decided which host showed
 * the message; now there is exactly one listener and one host.
 */
class DrinkEventNotifier(
    appScope: CoroutineScope = koinGet(),
    private val snackbar: SnackbarService = koinGet(),
    private val eventBus: EventBus = koinGet(),
    private val drinkService: DrinkService = koinGet(),
) {

    private val observer = EventObserver(appScope)

    fun start() {
        observer.observeEventsOfType<DrinkRecordAddedEvent> { showDrinkAdded(it.drink) }
        observer.observeEventsOfType<DrinkRecordDeletedEvent> { showDrinkDeleted(it.drink) }
    }

    private fun showDrinkAdded(drink: DrinkRecordInfo) {
        val strings = Strings.get()
        snackbar.showWithAction(strings.drink.drinkAdded(drink), strings.remove) {
            drinkService.deleteDrinkById(drink.id)
            logger.info("Removed drink ${drink.id} via undo")
            eventBus.post(DrinksInvalidatedEvent())
        }
    }

    private fun showDrinkDeleted(drink: DrinkRecordInfo) {
        val strings = Strings.get()
        snackbar.showWithAction(strings.drink.drinkDeleted(drink), strings.cancel) {
            val restored = drinkService.insertDrink(DrinkDetailsFromEditor.fromRecord(drink))
            logger.info("Restored $restored via undo")
            eventBus.post(DrinksInvalidatedEvent())
        }
    }
}
