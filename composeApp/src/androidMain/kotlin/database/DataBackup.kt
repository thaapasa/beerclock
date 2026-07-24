package fi.tuska.beerclock.database

import android.content.Context
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import fi.tuska.beerclock.logging.getLogger
import io.requery.android.database.sqlite.RequerySQLiteOpenHelperFactory
import java.io.File

private val logger = getLogger("DataBackup")

private fun escapePath(file: File) = file.absolutePath.replace("'", "''")

/**
 * Names of the data tables in the given attached database, read from its
 * sqlite_master so the set can never drift from the actual schema.
 */
private fun dataTables(driver: SqlDriver, schema: String): Set<String> =
    driver.executeQuery(
        null,
        """
        SELECT name FROM $schema.sqlite_master
        WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata'
        """.trimIndent(),
        { cursor ->
            val names = mutableSetOf<String>()
            while (cursor.next().value) {
                cursor.getString(0)?.let(names::add)
            }
            QueryResult.Value(names.toSet())
        },
        0
    ).value

/**
 * Writes a consistent snapshot of the live database into [target] using
 * VACUUM INTO. Unlike a file copy, this works safely while the connection is
 * open and includes content still sitting in the WAL.
 */
fun exportDatabaseSnapshot(driver: SqlDriver, target: File) {
    if (target.exists()) {
        // VACUUM INTO refuses to overwrite
        target.delete()
    }
    driver.execute(null, "VACUUM INTO '${escapePath(target)}'", 0)
    logger.info("Exported database snapshot (${target.length()} bytes)")
}

/**
 * The schema version recorded in an SQLite file (PRAGMA user_version).
 */
fun readSchemaVersion(file: File): Long =
    processSQLiteDatabase(file) { it.version.toLong() }

class BackupVersionTooNewException(backupVersion: Long, appVersion: Long) :
    IllegalStateException(
        "Backup has schema version $backupVersion, app supports at most $appVersion"
    )

/**
 * Replaces the live database content with the content of [source] (a backup
 * file), without ever closing or swapping the live connection:
 *
 * 1. If the backup is from an older app version, it is migrated in place to
 *    the current schema by opening it once with a schema-aware driver.
 *    Backups from newer versions are rejected.
 * 2. The migrated file is ATTACHed, its table set is checked against the live
 *    schema, and all data tables are replaced inside a single transaction — a
 *    failure or cancellation at any point rolls back, leaving the previous
 *    data intact.
 *
 * Query listeners are notified afterwards, so open query flows refresh.
 */
fun importDatabaseFromBackup(context: Context, db: BeerDatabase, driver: SqlDriver, source: File) {
    val currentVersion = BeerDatabase.Schema.version
    val backupVersion = readSchemaVersion(source)
    if (backupVersion > currentVersion) {
        throw BackupVersionTooNewException(backupVersion, currentVersion)
    }
    if (backupVersion < currentVersion) {
        logger.info("Migrating backup from schema $backupVersion to $currentVersion")
        // Opening with the schema runs the standard migrations against the
        // file. The driver opens its database lazily, so a statement must be
        // executed to actually trigger the open (and thus the migrations).
        AndroidSqliteDriver(
            schema = BeerDatabase.Schema,
            context = context,
            name = source.absolutePath,
            factory = RequerySQLiteOpenHelperFactory(),
        ).use { it.executeQuery(null, "PRAGMA user_version", { QueryResult.Unit }, 0) }
    }

    driver.execute(null, "ATTACH DATABASE '${escapePath(source)}' AS import_src", 0)
    try {
        val tables = dataTables(driver, "main")
        val backupTables = dataTables(driver, "import_src")
        check(tables == backupTables) {
            "Backup tables $backupTables do not match app schema tables $tables"
        }
        db.transaction {
            // FK checks are deferred to commit so the copy order doesn't need
            // to follow the foreign-key graph; the pragma resets on commit.
            driver.execute(null, "PRAGMA defer_foreign_keys = ON", 0)
            tables.forEach { driver.execute(null, "DELETE FROM $it", 0) }
            tables.forEach {
                driver.execute(null, "INSERT INTO $it SELECT * FROM import_src.$it", 0)
            }
        }
        driver.notifyListeners(*tables.toTypedArray())
    } finally {
        driver.execute(null, "DETACH DATABASE import_src", 0)
    }
    logger.info("Imported database content from backup (schema $backupVersion)")
}
