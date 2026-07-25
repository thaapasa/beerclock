package fi.tuska.beerclock.testutil

import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.events.EventBus
import fi.tuska.beerclock.settings.GlobalUserPreferences
import fi.tuska.beerclock.settings.PreferenceStore
import fi.tuska.beerclock.settings.UserPreferences
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * In-memory [PreferenceStore] for tests. Backing map is exposed so tests can
 * seed and inspect stored values directly.
 */
class FakePreferenceStore : PreferenceStore {
    val values = mutableMapOf<String, String>()

    override fun getString(key: String, defaultValue: String): String =
        values[key] ?: defaultValue

    override fun setString(key: String, value: String) {
        values[key] = value
    }
}

/**
 * Starts Koin with the minimal set of services that app-seam classes
 * (BacStatus, DrinkTimeService, ...) resolve via their koinGet() constructor
 * defaults. Pure domain tests can skip this and pass dependencies directly.
 *
 * Call from `@BeforeTest`, pair with [stopTestKoin] in `@AfterTest`.
 * Default prefs are deterministic: 70 kg male, 12 g/unit, so
 * volumeOfDistribution = 49.7 L and alcoholBurnOffRate = 7.455 g/h.
 */
fun startTestKoin(
    prefs: UserPreferences = UserPreferences(),
    store: PreferenceStore = FakePreferenceStore(),
): KoinApplication = startKoin {
    modules(
        module {
            single { store }
            single { GlobalUserPreferences(prefs) }
            single { EventBus() }
            single { DrinkTimeService(get()) }
        }
    )
}

fun stopTestKoin() = stopKoin()
