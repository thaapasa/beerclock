package fi.tuska.beerclock.ui.composables

import androidx.lifecycle.viewModelScope
import fi.tuska.beerclock.logging.getLogger
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

private val logger = getLogger("ViewModel")

// viewModelScope is a SupervisorJob, so one failed child coroutine (e.g. a DB
// error in a loader) doesn't cancel unrelated work like the periodic BAC
// refresh — but it has no default exception handler, so without this an
// unhandled failure would crash the app instead of surfacing in the log.
private val logErrors = CoroutineExceptionHandler { _, e ->
    logger.error("Unhandled error in ViewModel coroutine: $e")
}

/** Launch work in the ViewModel's scope, logging unhandled failures. */
fun androidx.lifecycle.ViewModel.launch(
    context: CoroutineContext = EmptyCoroutineContext,
    block: suspend CoroutineScope.() -> Unit,
): Job = viewModelScope.launch(context + logErrors, block = block)

/**
 * Interim bridge while Voyager-based retention is still in place: androidx
 * ViewModel plus the [Disposable] hook that [rememberWithDispose] and
 * [ScreenViewModelStores] call. Deleted when Navigation 3 per-destination
 * ViewModelStores take over disposal (ARCH-01 phase 2).
 */
open class ViewModel : androidx.lifecycle.ViewModel(), Disposable {

    override fun onDispose() {
        logger.debug("Disposing ${this::class.simpleName}")
        viewModelScope.cancel()
    }
}
