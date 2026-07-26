package fi.tuska.beerclock.di

import fi.tuska.beerclock.database.BeerDatabase
import fi.tuska.beerclock.database.DatabaseInfo
import fi.tuska.beerclock.database.DbInfoQueries
import fi.tuska.beerclock.drinks.DrinkActions
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.drinks.mix.MixedDrinksService
import fi.tuska.beerclock.events.EventBus
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.library.LibraryEditResults
import fi.tuska.beerclock.settings.GlobalUserPreferences
import fi.tuska.beerclock.settings.UserStore
import fi.tuska.beerclock.ui.composables.SnackbarService
import fi.tuska.beerclock.wear.WearSyncService
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

private val logger = getLogger("Koin")

fun initKoin(appDeclaration: KoinAppDeclaration = {}) =
    startKoin {
        appDeclaration()
        modules(platformModule(), commonModule())
    }

// called by iOS from iOSApp.swift: KoinKt.doInitKoin()
@Suppress("UNUSED")
fun initKoin() = initKoin {}

/**
 * Resolves a dependency from the global Koin instance. Used as a constructor
 * default so classes constructed outside Koin (ViewModels created in
 * composables) get the shared singletons, while tests can pass explicit
 * substitutes without touching global Koin state (ARCH-04).
 */
inline fun <reified T : Any> koinGet(): T = KoinPlatform.getKoin().get()

fun commonModule() = module {
    // Application-lifetime scope: the single owner for work that must survive
    // screen navigation (snackbars + undo actions, event notifications, wear
    // sync). A failed child must not kill the scope, hence SupervisorJob.
    single {
        CoroutineScope(
            SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, e ->
                logger.error("Unhandled error in app scope: ${e.stackTraceToString()}")
            }
        )
    }
    single { BeerDatabase(get()) }
    single(createdAtStart = true) { GlobalUserPreferences(UserStore.load(get())) }
    single(createdAtStart = true) {
        DatabaseInfo(
            sqliteVersion = DbInfoQueries(get()).dbVersion().executeAsOne(),
            databaseVersion = BeerDatabase.Schema.version
        )
    }
    single(createdAtStart = true) { EventBus() }
    single { SnackbarService(get()) }
    single { DrinkActions(get(), get()) }
    single { LibraryEditResults() }
    single { UserStore(get(), get()) }
    single { DrinkTimeService(get()) }
    // WearSyncService and DrinkService depend on each other; the sync service
    // takes DrinkService lazily to break the construction cycle
    single { WearSyncService(get(), get(), get(), lazy { get() }) }
    single { DrinkService(get(), get(), get()) }
    single { MixedDrinksService(get()) }
}

expect fun platformModule(): Module
