package fi.tuska.beerclock.ui.composables

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.logging.getLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val logger = getLogger("SnackbarService")

/**
 * The single app-level snackbar host (ARCH-02). All messages go through this
 * service, so they show on whatever screen is currently visible — previously
 * each ViewModel owned a host and a message could land on a host that was no
 * longer on screen.
 *
 * Only the latest message is shown: a new message cancels the current and any
 * queued ones instead of letting SnackbarHostState queue them up one by one.
 */
class SnackbarService(
    // Application scope: messages and their undo actions survive the screen
    // that triggered them
    private val scope: CoroutineScope = koinGet(),
) {
    val hostState = SnackbarHostState()

    private var current: Job? = null

    private fun showLatest(block: suspend () -> Unit) {
        // Cancelling the previous job dismisses its visible snackbar (and
        // drops it from the host's queue if it hasn't shown yet)
        current?.cancel()
        current = scope.launch { block() }
    }

    fun showMessage(message: String) = showLatest {
        hostState.showSnackbar(message)
    }

    fun showWithAction(message: String, actionLabel: String, onAction: suspend () -> Unit) =
        showLatest {
            // Short: with an actionLabel M3 defaults to Indefinite, which
            // would keep the message on screen until manually dismissed
            val result = hostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                // Launch outside the show job: a newer message dismisses this
                // snackbar by cancelling the show job, but must not cancel an
                // action that is already running
                scope.launch {
                    try {
                        onAction()
                    } catch (e: Exception) {
                        logger.error("Snackbar action failed: ${e.stackTraceToString()}")
                    }
                }
            }
        }

    companion object {
        fun get(): SnackbarService = koinGet()
    }
}
