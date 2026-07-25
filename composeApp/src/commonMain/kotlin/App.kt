package fi.tuska.beerclock

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import fi.tuska.beerclock.database.DatabaseInfo
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.graphs.GraphTheme
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.disclosure.DisclosureScreen
import fi.tuska.beerclock.screens.today.HomeScreen
import fi.tuska.beerclock.settings.GlobalUserPreferences
import fi.tuska.beerclock.ui.composables.ViewModel
import cafe.adriel.voyager.navigator.CurrentScreen
import fi.tuska.beerclock.screens.history.HistoryScreen
import fi.tuska.beerclock.screens.statistics.StatisticsScreen
import fi.tuska.beerclock.ui.composables.ScreenViewModelCleanup
import fi.tuska.beerclock.ui.composables.ScreenViewModelStores
import fi.tuska.beerclock.ui.composables.rememberWithDispose
import fi.tuska.beerclock.ui.theme.AppTheme

private val logger = getLogger("App")

@Composable
fun App() {
    val vm = rememberWithDispose { AppDataViewModel() }
    AppTheme {
        GraphTheme {
            Navigator(
                screen = vm.getHomeScreen()
            ) { navigator ->
                ScreenViewModelCleanup(navigator)
                CurrentScreen()
            }
        }
    }
}

class AppDataViewModel(
    private val dbInfo: DatabaseInfo = koinGet(),
    private val prefs: GlobalUserPreferences = koinGet(),
) : ViewModel() {

    private fun hasAgreedToDisclosure() = prefs.prefs.hasAgreedDisclosure

    init {
        // Tab-root ViewModels live for the app's lifetime: replaceAll-based
        // tab navigation removes these screens from the stack on every switch
        listOf(HomeScreen, HistoryScreen(), StatisticsScreen()).forEach {
            ScreenViewModelStores.markPermanent(it.key)
        }
        logger.info("BeerClock starting with SQLite ${dbInfo.sqliteVersion}, DB version ${dbInfo.databaseVersion}")
        logger.info("User ${if (hasAgreedToDisclosure()) "has" else "has not"} agreed to disclosure")
    }

    /**
     * Deliberately evaluated once at startup, non-reactive (ARCH-08i): this
     * only picks the initial screen for the navigator. When the user agrees
     * to the disclosure, DisclosureScreen itself navigates to HomeScreen, so
     * nothing needs to re-evaluate this while the app is running.
     */
    fun getHomeScreen(): Screen = when {
        hasAgreedToDisclosure() -> HomeScreen
        else -> DisclosureScreen
    }
}
