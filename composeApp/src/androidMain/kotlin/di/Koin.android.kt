package fi.tuska.beerclock.di

import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import fi.tuska.beerclock.database.BeerDatabase
import fi.tuska.beerclock.settings.AndroidPreferenceStore
import fi.tuska.beerclock.settings.PreferenceStore
import io.requery.android.database.sqlite.RequerySQLiteOpenHelperFactory
import org.koin.dsl.module

/**
 * Define Android-specific dependencies
 */
actual fun platformModule() = module {
    single<SqlDriver> {
        AndroidSqliteDriver(
            schema = BeerDatabase.Schema,
            context = get(),
            name = "beerdatabase.db",
            factory = RequerySQLiteOpenHelperFactory(),
            callback = object : AndroidSqliteDriver.Callback(BeerDatabase.Schema) {
                override fun onConfigure(db: SupportSQLiteDatabase) {
                    super.onConfigure(db)
                    // Per-connection setting; must be enabled in the driver
                    // config so every connection gets it
                    db.setForeignKeyConstraintsEnabled(true)
                }
            },
        )
    }
    single<PreferenceStore> { AndroidPreferenceStore(get()) }
}
