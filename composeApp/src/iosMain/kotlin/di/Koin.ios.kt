package fi.tuska.beerclock.di

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import fi.tuska.beerclock.database.BeerDatabase
import fi.tuska.beerclock.settings.IosPreferenceStore
import fi.tuska.beerclock.settings.PreferenceStore
import org.koin.dsl.module

/**
 * Define iOS-specific dependencies
 */
actual fun platformModule() = module {
    single<SqlDriver> {
        NativeSqliteDriver(
            schema = BeerDatabase.Schema,
            name = "beerdatabase.db",
            onConfiguration = { config ->
                // Foreign keys are per-connection and the native driver pools
                // connections, so this must be set in the configuration, not
                // via a one-off PRAGMA query
                config.copy(
                    extendedConfig = config.extendedConfig.copy(foreignKeyConstraints = true)
                )
            },
        )
    }
    single<PreferenceStore> { IosPreferenceStore() }
}
