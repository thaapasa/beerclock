package fi.tuska.beerclock.events


import fi.tuska.beerclock.di.koinGet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

class EventBus {
    // No replay: the app-level DrinkEventNotifier is alive before any event is
    // posted, so events no longer need to outlive their emission (ARCH-02)
    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 10)
    val events = _events.asSharedFlow()

    suspend fun post(event: Event) {
        _events.emit(event)
    }
}


class EventObserver(
    val coroutineScope: CoroutineScope,
    val eventBus: EventBus = koinGet(),
) {

    // Generic function to observe specific event types
    inline fun <reified T : Event> observeEventsOfType(
        crossinline onEvent: (T) -> Unit,
    ) {
        coroutineScope.launch {
            eventBus.events
                .filterIsInstance<T>()
                .collect { event ->
                    onEvent(event)
                }
        }
    }
}
