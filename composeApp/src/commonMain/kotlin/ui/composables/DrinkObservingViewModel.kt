package fi.tuska.beerclock.ui.composables

import androidx.compose.material3.SnackbarHostState
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.events.DrinkRecordAddedEvent
import fi.tuska.beerclock.events.DrinkRecordDeletedEvent
import fi.tuska.beerclock.events.DrinkRecordUpdatedEvent
import fi.tuska.beerclock.events.DrinksInvalidatedEvent
import fi.tuska.beerclock.events.EventObserver
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent

/**
 * Base class for ViewModels showing drink data: reloads via [invalidateDrinks]
 * whenever drink data changes anywhere in the app. Snackbar notifications for
 * these events come from the app-level DrinkEventNotifier (ARCH-02), not from
 * the screens.
 */
open class DrinkObservingViewModel(
    snackbar: SnackbarHostState,
) : SnackbarViewModel(snackbar),
    KoinComponent {

    protected val drinkService = DrinkService()
    protected open suspend fun invalidateDrinks() {}

    protected val eventObserver = EventObserver(scope())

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
