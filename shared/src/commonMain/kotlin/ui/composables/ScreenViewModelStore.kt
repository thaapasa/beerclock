package fi.tuska.beerclock.ui.composables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.Navigator
import fi.tuska.beerclock.logging.getLogger

private val logger = getLogger("ScreenViewModelStore")

/**
 * Retains ViewModels across navigation and (on Android) configuration changes
 * (ARCH-01). Keyed by Voyager's screen key, which is class-name based and
 * therefore stable across screen re-instantiation.
 *
 * Screens marked permanent (the bottom-bar tab roots) keep their ViewModels
 * for the app's lifetime, because tab switching uses replaceAll and removes
 * them from the stack. Everything else is disposed when its screen leaves the
 * navigation stack.
 *
 * This is a deliberately small bridge: the plan is to replace Voyager with
 * Navigation 3 once its multiplatform support matures, which brings proper
 * per-destination ViewModel stores and makes this class deletable. See
 * ARCH-01 in docs/fix-plan/architecture.md.
 */
object ScreenViewModelStores {

    private class Entry(val contentKey: Any?, val vm: Disposable)

    private val stores = mutableMapOf<ScreenKey, MutableMap<String, Entry>>()
    private val permanentKeys = mutableSetOf<ScreenKey>()

    fun markPermanent(key: ScreenKey) {
        permanentKeys += key
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Disposable> getOrCreate(
        screenKey: ScreenKey,
        slot: String,
        contentKey: Any?,
        create: () -> T,
    ): T {
        val slots = stores.getOrPut(screenKey) { mutableMapOf() }
        val existing = slots[slot]
        if (existing != null && existing.contentKey == contentKey) {
            return existing.vm as T
        }
        existing?.vm?.onDispose()
        val vm = create()
        logger.debug("Created ${vm::class.simpleName} for $screenKey")
        slots[slot] = Entry(contentKey, vm)
        return vm
    }

    /** Disposes stores for screens that are no longer on the nav stack. */
    fun retainOnly(activeKeys: Set<ScreenKey>) {
        val remove = stores.keys - activeKeys - permanentKeys
        remove.forEach { key ->
            logger.debug("Disposing ViewModels for $key")
            stores.remove(key)?.values?.forEach { it.vm.onDispose() }
        }
    }

    /** Disposes everything; call when the app is really exiting. */
    fun clearAll() {
        stores.values.flatMap { it.values }.forEach { it.vm.onDispose() }
        stores.clear()
    }
}

/**
 * Like [rememberWithDispose], but the ViewModel survives the screen leaving
 * the composition (tab switches, rotation) and is disposed when the screen
 * leaves the navigation stack — or never, for permanent tab-root screens.
 * A change of [contentKey] disposes the previous instance and creates a new
 * one (used by screens whose parameters select the shown data).
 */
@Composable
inline fun <reified T : Disposable> Screen.rememberScreenViewModel(
    contentKey: Any? = null,
    noinline create: @androidx.compose.runtime.DisallowComposableCalls () -> T,
): T = remember(key, contentKey) {
    ScreenViewModelStores.getOrCreate(key, T::class.simpleName ?: "vm", contentKey, create)
}

/**
 * Watches the navigator stack and disposes retained ViewModels of screens
 * that have been popped or replaced away. Install once at the root navigator.
 */
@Composable
fun ScreenViewModelCleanup(navigator: Navigator) {
    LaunchedEffect(navigator) {
        snapshotFlow { navigator.items.map { it.key }.toSet() }
            .collect { ScreenViewModelStores.retainOnly(it) }
    }
}
