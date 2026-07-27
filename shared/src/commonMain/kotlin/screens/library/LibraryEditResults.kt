package fi.tuska.beerclock.screens.library

import fi.tuska.beerclock.drinks.DrinkInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

sealed class LibraryEditResult {
    /** Token of the opener (from the editor destination); see [LibraryEditResults]. */
    abstract val requester: String
    abstract val drink: DrinkInfo

    data class Added(override val requester: String, override val drink: DrinkInfo) :
        LibraryEditResult()

    data class Updated(override val requester: String, override val drink: DrinkInfo) :
        LibraryEditResult()
}

/**
 * Hands the result of a library drink editor back to the screen the editor
 * was opened from (category jump, scroll-to-item, undo snackbar). The editors
 * are separate navigation destinations with serializable parameters, so they
 * cannot carry a result callback; the opener instead generates a requester
 * token, passes it through the editor destination, and [consume]s results
 * carrying its own token — several callers can be alive at once (library
 * screen, its twin embedded in the drink search, the mix calculator) and only
 * the one that opened the editor reacts.
 *
 * State semantics on purpose: unlike a fired event, the result stays until
 * its owner handles it, so it cannot be missed while the owner is not
 * composed; it is cleared after handling so a ViewModel created later does
 * not replay it.
 */
class LibraryEditResults {

    private val results = MutableStateFlow<LibraryEditResult?>(null)

    fun post(result: LibraryEditResult) {
        results.value = result
    }

    /**
     * Handles results addressed to [requester], clearing each handled result.
     * Never returns; run inside the owning ViewModel's scope.
     */
    suspend fun consume(requester: String, handler: suspend (LibraryEditResult) -> Unit) {
        results.filterNotNull().collect { result ->
            if (result.requester == requester) {
                handler(result)
                results.compareAndSet(result, null)
            }
        }
    }
}
