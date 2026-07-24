package fi.tuska.beerclock.events

import fi.tuska.beerclock.drinks.DrinkDetailsFromEditor
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.ui.composables.SnackbarService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

private val logger = getLogger("DrinkEventNotifier")

/**
 * Single app-level listener that turns drink events into snackbar
 * notifications with undo actions (ARCH-02). Previously every screen's
 * ViewModel observed the events and consume-flags decided which host showed
 * the message; now there is exactly one listener and one host.
 */
class DrinkEventNotifier : KoinComponent {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val observer = EventObserver(scope)
    private val snackbar: SnackbarService = get()
    private val eventBus: EventBus = get()

    fun start() {
        observer.observeEventsOfType<DrinkRecordAddedEvent> { showDrinkAdded(it.drink) }
        observer.observeEventsOfType<DrinkRecordDeletedEvent> { showDrinkDeleted(it.drink) }
    }

    private fun showDrinkAdded(drink: DrinkRecordInfo) {
        val strings = Strings.get()
        snackbar.showWithAction(strings.drink.drinkAdded(drink), strings.remove) {
            DrinkService().deleteDrinkById(drink.id)
            logger.info("Removed drink ${drink.id} via undo")
            eventBus.post(DrinksInvalidatedEvent())
        }
    }

    private fun showDrinkDeleted(drink: DrinkRecordInfo) {
        val strings = Strings.get()
        snackbar.showWithAction(strings.drink.drinkDeleted(drink), strings.cancel) {
            val restored = DrinkService().insertDrink(DrinkDetailsFromEditor.fromRecord(drink))
            logger.info("Restored $restored via undo")
            eventBus.post(DrinksInvalidatedEvent())
        }
    }
}
