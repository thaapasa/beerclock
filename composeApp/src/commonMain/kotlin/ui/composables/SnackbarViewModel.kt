package fi.tuska.beerclock.ui.composables

import androidx.compose.material3.SnackbarHostState

/**
 * Messages route to the app-level [SnackbarService] (ARCH-02). The host-state
 * constructor parameter is accepted for call-site compatibility but ignored;
 * `snackbar` always resolves to the shared host.
 */
open class SnackbarViewModel(
    @Suppress("unused") legacyHost: SnackbarHostState? = null,
) : ViewModel() {

    val snackbar: SnackbarHostState get() = SnackbarService.get().hostState

    fun showMessage(message: String) = SnackbarService.get().showMessage(message)

    fun showWithAction(message: String, actionLabel: String, onAction: suspend () -> Unit) =
        SnackbarService.get().showWithAction(message, actionLabel, onAction)
}
