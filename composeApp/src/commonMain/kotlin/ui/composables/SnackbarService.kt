package fi.tuska.beerclock.ui.composables

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import fi.tuska.beerclock.logging.getLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent

private val logger = getLogger("SnackbarService")

/**
 * The single app-level snackbar host (ARCH-02). All messages go through this
 * service, so they show on whatever screen is currently visible — previously
 * each ViewModel owned a host and a message could land on a host that was no
 * longer on screen.
 */
class SnackbarService {
    val hostState = SnackbarHostState()

    // Application scope: messages and their undo actions survive the screen
    // that triggered them
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun showMessage(message: String) {
        scope.launch {
            hostState.showSnackbar(message)
        }
    }

    fun showWithAction(message: String, actionLabel: String, onAction: suspend () -> Unit) {
        scope.launch {
            val result = hostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                withDismissAction = true,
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

    companion object : KoinComponent {
        fun get(): SnackbarService = getKoin().get()
    }
}
