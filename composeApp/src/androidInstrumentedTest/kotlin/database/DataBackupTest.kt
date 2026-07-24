package fi.tuska.beerclock.database

import androidx.test.platform.app.InstrumentationRegistry
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import io.requery.android.database.sqlite.SQLiteDatabase
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * TEST-04 / BUG-02: import/export against the real on-device database and
 * requery SQLite driver. Runs in the app process, so Koin is already started
 * by BeerApplication. Each test snapshots the current data first and restores
 * it afterwards, so existing data on the device/emulator survives.
 *
 * Run manually (not in CI): ./gradlew :composeApp:connectedDebugAndroidTest
 */
class DataBackupTest : KoinComponent {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = get<BeerDatabase>()
    private val driver = get<SqlDriver>()

    private val restorePoint = File(context.cacheDir, "test-restore.db").also {
        exportDatabaseSnapshot(driver, it)
    }

    @AfterTest
    fun restoreOriginalData() {
        importDatabaseFromBackup(context, db, driver, restorePoint)
        restorePoint.delete()
    }

    private fun countRows(driver: SqlDriver, table: String): Long =
        driver.executeQuery(
            null,
            "SELECT COUNT(*) FROM $table",
            { cursor ->
                cursor.next()
                QueryResult.Value(cursor.getLong(0) ?: 0L)
            },
            0
        ).value

    private fun addTestDrink() {
        db.drinkRecordQueries.insert(
            time = 12345,
            producer = "TestBrewery",
            name = "InstrumentedTestLager",
            rating = null,
            note = null,
            category = null,
            quantityLiters = 0.33,
            abv = 0.046,
            image = "beer1",
        )
    }

    @Test
    fun exportedSnapshotRoundTripsThroughImport() {
        val backup = File(context.cacheDir, "test-backup.db")
        try {
            exportDatabaseSnapshot(driver, backup)
            assertEquals(BeerDatabase.Schema.version, readSchemaVersion(backup))

            val original = countRows(driver, "drinkRecord")
            addTestDrink()
            assertEquals(original + 1, countRows(driver, "drinkRecord"))

            importDatabaseFromBackup(context, db, driver, backup)
            assertEquals(original, countRows(driver, "drinkRecord"))
        } finally {
            backup.delete()
        }
    }

    @Test
    fun importRejectsBackupFromNewerAppVersion() {
        val backup = File(context.cacheDir, "test-newer.db")
        try {
            exportDatabaseSnapshot(driver, backup)
            SQLiteDatabase.openDatabase(backup.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.version = (BeerDatabase.Schema.version + 1).toInt()
            }

            val before = countRows(driver, "drinkRecord")
            assertFailsWith<BackupVersionTooNewException> {
                importDatabaseFromBackup(context, db, driver, backup)
            }
            // Live data untouched by the rejected import
            assertEquals(before, countRows(driver, "drinkRecord"))
        } finally {
            backup.delete()
        }
    }

    @Test
    fun importMigratesBackupFromOlderAppVersion() {
        val backup = File(context.cacheDir, "test-older.db")
        try {
            // Version-1 backup: drinkRecord lacks producer/rating/note, so the
            // import only works if the migrations actually run on the file
            seedVersion1Database(backup)

            importDatabaseFromBackup(context, db, driver, backup)

            val records = db.drinkRecordQueries.selectByTime(0, 100000).executeAsList()
            assertEquals(1, records.size)
            assertEquals("Migration Lager", records.first().name)
            assertEquals(1L, countRows(driver, "drinkLibrary"))
        } finally {
            backup.delete()
        }
    }

    @Test
    fun failedImportRollsBackWithoutDataLoss() {
        val backup = File(context.cacheDir, "test-broken.db")
        try {
            exportDatabaseSnapshot(driver, backup)
            // Break the backup: drop a table so it no longer matches the schema
            SQLiteDatabase.openDatabase(backup.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.execSQL("DROP TABLE mixedDrinkComponent")
            }

            addTestDrink()
            val before = countRows(driver, "drinkRecord")
            assertFailsWith<Exception> {
                importDatabaseFromBackup(context, db, driver, backup)
            }
            // Import aborted: nothing was deleted
            assertEquals(before, countRows(driver, "drinkRecord"))
        } finally {
            backup.delete()
        }
    }
}
