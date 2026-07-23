package fi.tuska.beerclock.ui.composables

import fi.tuska.beerclock.logging.getLogger
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

private val logger = getLogger("ViewModel")

// SupervisorJob so one failed child coroutine (e.g. a DB error in a loader)
// doesn't cancel the whole scope and silently stop unrelated work like the
// periodic BAC refresh. Failures surface in the log instead.
private fun viewModelScope(): CoroutineScope = CoroutineScope(
    SupervisorJob() +
        Dispatchers.Main.immediate +
        CoroutineExceptionHandler { _, e ->
            logger.error("Unhandled error in ViewModel coroutine: $e")
        }
)

open class ViewModel : CoroutineScope by viewModelScope(), Disposable {

    protected var isDisposed = false
        private set

    override fun onDispose() {
        logger.debug("Disposing ${this::class.simpleName}")
        cancel() // Cancel all coroutines when the ViewModel is cleared
        isDisposed = true
    }

    fun scope(): CoroutineScope {
        return this
    }
}
