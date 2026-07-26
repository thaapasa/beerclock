package fi.tuska.beerclock.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import fi.tuska.beerclock.logging.getLogger

private val logger = getLogger("AppNavigator")

/**
 * Owned back-stack management on top of Navigation 3's [NavBackStack].
 * Screens reach this through [LocalNavigator]. ViewModels never hold it:
 * navigation callbacks are passed per call, so a rotation-surviving
 * ViewModel cannot capture a stale stack.
 */
class AppNavigator(private val backStack: NavBackStack<NavKey>) {

    /** Topmost destination; the bottom bar derives tab selection from this. */
    val current: NavKey get() = backStack.last()

    /**
     * No-op when [destination] equals the current top: no flow in the app
     * stacks two identical destinations on purpose, but gesture callbacks
     * and double-taps can fire the same push more than once (a swipe used to
     * push the same editor up to four times), and every duplicate costs the
     * user an extra back press.
     */
    fun push(destination: Destination) {
        if (backStack.last() == destination) {
            logger.debug("push skipped, $destination already topmost")
            return
        }
        backStack.add(destination)
        logStack("push")
    }

    /** Pops [count] entries, stopping at the stack root (same as Voyager's pop). */
    fun pop(count: Int = 1) {
        repeat(count) {
            if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        }
        logStack("pop")
    }

    fun replace(destination: Destination) {
        backStack[backStack.lastIndex] = destination
        logStack("replace")
    }

    /** Bottom-bar tab switch: reset the stack to the tab root (the old replaceAll semantics). */
    fun switchTo(root: Destination) {
        backStack.clear()
        backStack.add(root)
        logStack("switchTo")
    }

    private fun logStack(op: String) =
        logger.debug("$op -> [${backStack.joinToString { it::class.simpleName ?: "?" }}]")
}

val LocalNavigator = staticCompositionLocalOf<AppNavigator> {
    error("AppNavigator is not installed")
}

/**
 * App-level ViewModelStoreOwner (the Activity on Android), installed by App.
 * Tab-root ViewModels are scoped here with stable keys so they survive tab
 * switches — switching tabs resets the back stack, which would clear a
 * per-destination ViewModelStore.
 */
val LocalAppViewModelStoreOwner = staticCompositionLocalOf<ViewModelStoreOwner> {
    error("App-level ViewModelStoreOwner is not installed")
}

/** A ViewModel retained for the app's lifetime, keyed in the app-level store. */
@Composable
inline fun <reified T : ViewModel> rememberTabRootViewModel(
    key: String,
    noinline create: () -> T,
): T = viewModel(viewModelStoreOwner = LocalAppViewModelStoreOwner.current, key = key) { create() }
