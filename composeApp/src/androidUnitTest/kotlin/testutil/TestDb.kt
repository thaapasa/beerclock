package fi.tuska.beerclock.testutil

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import fi.tuska.beerclock.database.BeerDatabase

/**
 * Runs [block] against a fresh in-memory SQLite database with the current
 * schema. JVM-only (JDBC driver) — usable from android unit tests, which is
 * how common tests run on the command line and in CI.
 */
fun withTestDatabase(block: (db: BeerDatabase) -> Unit) {
    JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
        // Match production driver config (BUG-06): FKs are per-connection
        driver.execute(null, "PRAGMA foreign_keys = ON", 0)
        BeerDatabase.Schema.create(driver)
        block(BeerDatabase(driver))
    }
}
