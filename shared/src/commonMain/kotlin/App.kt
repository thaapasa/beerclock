package fi.tuska.beerclock

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import fi.tuska.beerclock.database.DatabaseInfo
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.graphs.GraphTheme
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.AppNavigator
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalAppViewModelStoreOwner
import fi.tuska.beerclock.screens.LocalNavigator
import fi.tuska.beerclock.screens.about.AboutScreen
import fi.tuska.beerclock.screens.disclosure.DisclosureScreen
import fi.tuska.beerclock.screens.drinks.create.AddDrinkScreen
import fi.tuska.beerclock.screens.drinks.modify.EditDrinkScreen
import fi.tuska.beerclock.screens.history.HistoryScreen
import fi.tuska.beerclock.screens.library.DrinkLibraryScreen
import fi.tuska.beerclock.screens.library.create.CreateDrinkInfoScreen
import fi.tuska.beerclock.screens.library.modify.EditDrinkInfoScreen
import fi.tuska.beerclock.screens.mixcalculator.MixedDrinkEditorScreen
import fi.tuska.beerclock.screens.mixcalculator.MixedDrinksScreen
import fi.tuska.beerclock.screens.navSavedStateConfiguration
import fi.tuska.beerclock.screens.newdrink.NewDrinkSearchScreen
import fi.tuska.beerclock.screens.settings.SettingsScreen
import fi.tuska.beerclock.screens.statistics.StatisticsScreen
import fi.tuska.beerclock.screens.today.HomeScreen
import fi.tuska.beerclock.settings.GlobalUserPreferences
import fi.tuska.beerclock.ui.theme.AppTheme

private val logger = getLogger("App")

@Composable
fun App() {
    val vm = viewModel { AppDataViewModel() }
    AppTheme {
        GraphTheme {
            val backStack = rememberNavBackStack(navSavedStateConfiguration, vm.startDestination)
            val navigator = remember(backStack) { AppNavigator(backStack) }
            // Activity-scoped on Android (survives rotation); iOS has no
            // config changes, so a composition-scoped fallback store is fine
            val appVmOwner = LocalViewModelStoreOwner.current ?: remember {
                object : ViewModelStoreOwner {
                    override val viewModelStore = ViewModelStore()
                }
            }
            CompositionLocalProvider(
                LocalNavigator provides navigator,
                LocalAppViewModelStoreOwner provides appVmOwner,
            ) {
                // All navigation is instant (like the Voyager setup was);
                // reintroduce transitions deliberately if some drill-in
                // would benefit
                val instant = ContentTransform(EnterTransition.None, ExitTransition.None)
                NavDisplay(
                    backStack = backStack,
                    onBack = { navigator.pop() },
                    transitionSpec = { instant },
                    popTransitionSpec = { instant },
                    predictivePopTransitionSpec = { instant },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = entryProvider {
                        entry<Destination.Home> { HomeScreen() }
                        entry<Destination.Disclosure> { DisclosureScreen() }
                        entry<Destination.History> { HistoryScreen(it) }
                        entry<Destination.Statistics> { StatisticsScreen(it) }
                        entry<Destination.Settings> { SettingsScreen() }
                        entry<Destination.About> { AboutScreen() }
                        entry<Destination.MixedDrinks> { MixedDrinksScreen() }
                        entry<Destination.MixedDrinkEditor> { MixedDrinkEditorScreen(it) }
                        entry<Destination.DrinkLibrary> { DrinkLibraryScreen(it) }
                        entry<Destination.CreateDrinkInfo> { CreateDrinkInfoScreen(it) }
                        entry<Destination.EditDrinkInfo> { EditDrinkInfoScreen(it) }
                        entry<Destination.AddDrink> { AddDrinkScreen(it) }
                        entry<Destination.EditDrink> { EditDrinkScreen(it) }
                        entry<Destination.NewDrinkSearch> { NewDrinkSearchScreen(it) }
                    }
                )
            }
        }
    }
}

class AppDataViewModel(
    private val dbInfo: DatabaseInfo = koinGet(),
    private val prefs: GlobalUserPreferences = koinGet(),
) : ViewModel() {

    init {
        logger.info("BeerClock starting with SQLite ${dbInfo.sqliteVersion}, DB version ${dbInfo.databaseVersion}")
        logger.info("User ${if (hasAgreedToDisclosure()) "has" else "has not"} agreed to disclosure")
    }

    private fun hasAgreedToDisclosure() = prefs.prefs.hasAgreedDisclosure

    /**
     * Deliberately evaluated once at startup, non-reactive (ARCH-08i): this
     * only picks the initial destination. When the user agrees to the
     * disclosure, the disclosure screen itself navigates to Home, so nothing
     * needs to re-evaluate this while the app is running.
     */
    val startDestination: Destination = when {
        hasAgreedToDisclosure() -> Destination.Home
        else -> Destination.Disclosure
    }
}
