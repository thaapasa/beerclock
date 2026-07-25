package fi.tuska.beerclock.ui.composables

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.logging.getLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val logger = getLogger("SnackbarService")

/**
 * The single app-level snackbar host (ARCH-02). All messages go through this
 * service, so they show on whatever screen is currently visible — previously
 * each ViewModel owned a host and a message could land on a host that was no
 * longer on screen.
 */
class SnackbarService(
    // Application scope: messages and their undo actions survive the screen
    // that triggered them
    private val scope: CoroutineScope = koinGet(),
) {
    val hostState = SnackbarHostState()

    fun showMessage(message: String) {
        scope.launch {
            hostState.showSnackbar(message)
        }
    }

    fun showWithAction(message: String, actionLabel: String, onAction: suspend () -> Unit) {
        scope.launch {
            // Short: with an actionLabel M3 defaults to Indefinite, which
            // would keep the message on screen until manually dismissed
            val result = hostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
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
