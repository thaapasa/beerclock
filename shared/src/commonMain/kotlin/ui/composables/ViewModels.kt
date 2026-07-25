package fi.tuska.beerclock.ui.composables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fi.tuska.beerclock.logging.getLogger
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
fun ViewModel.launch(
    context: CoroutineContext = EmptyCoroutineContext,
    block: suspend CoroutineScope.() -> Unit,
): Job = viewModelScope.launch(context + logErrors, block = block)
