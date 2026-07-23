package fi.tuska.beerclock.database

import android.content.Context
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import fi.tuska.beerclock.logging.getLogger
import io.requery.android.database.sqlite.RequerySQLiteOpenHelperFactory
import java.io.File

private val logger = getLogger("DataBackup")

/**
 * Tables copied by import, in an order that satisfies foreign keys when
 * inserting; deletion runs in reverse.
 */
private val dataTables = listOf("drinkLibrary", "drinkRecord", "mixedDrink", "mixedDrinkComponent")

private fun escapePath(file: File) = file.absolutePath.replace("'", "''")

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
 * 2. The migrated file is ATTACHed and all data tables are replaced inside a
 *    single transaction — a failure or cancellation at any point rolls back,
 *    leaving the previous data intact.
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
        db.transaction {
            dataTables.reversed().forEach { driver.execute(null, "DELETE FROM $it", 0) }
            dataTables.forEach {
                driver.execute(null, "INSERT INTO $it SELECT * FROM import_src.$it", 0)
            }
        }
    } finally {
        driver.execute(null, "DETACH DATABASE import_src", 0)
    }
    driver.notifyListeners(*dataTables.toTypedArray())
    logger.info("Imported database content from backup (schema $backupVersion)")
}

/**
 * Row count of a table on the live connection.
 */
fun countRows(driver: SqlDriver, table: String): Long =
    driver.executeQuery(
        null,
        "SELECT COUNT(*) FROM $table",
        { cursor ->
            cursor.next()
            QueryResult.Value(cursor.getLong(0) ?: 0L)
        },
        0
    ).value
