package fi.tuska.beerclock.screens.library

import fi.tuska.beerclock.drinks.DrinkInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class LibraryEditResult {
    abstract val drink: DrinkInfo

    data class Added(override val drink: DrinkInfo) : LibraryEditResult()
    data class Updated(override val drink: DrinkInfo) : LibraryEditResult()
}

/**
 * Hands the result of a library drink editor back to the screen the editor
 * was opened from (category jump, scroll-to-item, undo snackbar). The editors
 * are separate navigation destinations with serializable parameters, so they
 * cannot carry a result callback; the caller's ViewModel survives beneath the
 * editor and collects [results] instead.
 *
 * State semantics on purpose: unlike a fired event, the result stays until a
 * collector handles it, so it cannot be missed while the caller is not
 * composed. Handlers call [clear] so ViewModels created later don't replay a
 * stale result.
 */
class LibraryEditResults {

    private val _results = MutableStateFlow<LibraryEditResult?>(null)
    val results: StateFlow<LibraryEditResult?> = _results.asStateFlow()

    fun post(result: LibraryEditResult) {
        _results.value = result
    }

    fun clear(handled: LibraryEditResult) {
        _results.compareAndSet(handled, null)
    }
}
