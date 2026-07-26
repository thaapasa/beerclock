package fi.tuska.beerclock.ui.composables

import androidx.lifecycle.viewModelScope
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.events.DrinkRecordAddedEvent
import fi.tuska.beerclock.events.DrinkRecordDeletedEvent
import fi.tuska.beerclock.events.DrinkRecordUpdatedEvent
import fi.tuska.beerclock.events.DrinksInvalidatedEvent
import fi.tuska.beerclock.events.EventBus
import fi.tuska.beerclock.events.EventObserver

/**
 * Base class for ViewModels showing drink data: reloads via [invalidateDrinks]
 * whenever drink data changes anywhere in the app. Snackbar notifications for
 * these events come from the app-level DrinkEventNotifier (ARCH-02), not from
 * the screens.
 */
open class DrinkObservingViewModel(
    protected val drinkService: DrinkService = koinGet(),
    private val eventBus: EventBus = koinGet(),
) : SnackbarViewModel() {

    protected open suspend fun invalidateDrinks() {}

    /**
     * Deletes the drink and posts the event that drives the undo snackbar.
     * The undo flow itself calls DrinkService.deleteDrinkById directly, so
     * this must stay out of the service to avoid re-posting the event.
     */
    fun deleteDrink(drink: DrinkRecordInfo) {
        launch {
            drinkService.deleteDrinkById(drink.id)
            eventBus.post(DrinkRecordDeletedEvent(drink))
        }
    }

    protected val eventObserver = EventObserver(viewModelScope)

    init {
        eventObserver.observeEventsOfType<DrinkRecordAddedEvent> { invalidate() }
        eventObserver.observeEventsOfType<DrinkRecordDeletedEvent> { invalidate() }
        eventObserver.observeEventsOfType<DrinkRecordUpdatedEvent> { invalidate() }
        eventObserver.observeEventsOfType<DrinksInvalidatedEvent> { invalidate() }
    }

    private fun invalidate() {
        launch { invalidateDrinks() }
    }
}
