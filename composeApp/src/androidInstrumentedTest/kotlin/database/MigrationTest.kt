package fi.tuska.beerclock.database

import androidx.test.platform.app.InstrumentationRegistry
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import io.requery.android.database.sqlite.RequerySQLiteOpenHelperFactory
import io.requery.android.database.sqlite.SQLiteDatabase
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * TEST-04: runs the real .sqm migrations against an on-device SQLite file
 * seeded with schema-version-1 data, through the same requery driver the app
 * uses. Complements the build-time verifySqlDelightMigration task, which
 * checks schema shape but not data survival.
 *
 * The version-1 DDL below is dumped from the committed schema snapshot
 * composeApp/src/commonMain/sqldelight/databases/1.db.
 */
/**
 * Creates an SQLite file at [dbFile] with the version-1 schema, seeded with
 * one library drink and one drink record named 'Migration Lager'. Also used
 * by [DataBackupTest] to simulate a backup from an older app version.
 */
fun seedVersion1Database(dbFile: File) {
    dbFile.delete()
    SQLiteDatabase.openOrCreateDatabase(dbFile.path, null).use { db ->
        db.execSQL(
            """CREATE TABLE drinkLibrary (
              id INTEGER PRIMARY KEY NOT NULL,
              name TEXT NOT NULL COLLATE NOCASE,
              created INTEGER NOT NULL,
              updated INTEGER NOT NULL,
              category TEXT,
              quantity_liters REAL NOT NULL,
              abv REAL NOT NULL,
              image TEXT NOT NULL,
              drink_count INTEGER NOT NULL DEFAULT 0
            )"""
        )
        db.execSQL(
            """CREATE TABLE drinkRecord (
              id INTEGER PRIMARY KEY NOT NULL,
              import_id INTEGER UNIQUE,
              time INTEGER NOT NULL,
              name TEXT NOT NULL,
              category TEXT,
              quantity_liters REAL NOT NULL,
              abv REAL NOT NULL,
              image TEXT NOT NULL
            )"""
        )
        db.execSQL("CREATE UNIQUE INDEX drinkLibrary_name_idx ON drinkLibrary(name)")
        db.execSQL("CREATE INDEX drinkRecord_time ON drinkRecord(time)")
        db.execSQL(
            "INSERT INTO drinkLibrary(name, created, updated, quantity_liters, abv, image)" +
                " VALUES ('Migration Lager', 100, 100, 0.33, 0.046, 'beer1')"
        )
        db.execSQL(
            "INSERT INTO drinkRecord(time, name, quantity_liters, abv, image)" +
                " VALUES (12345, 'Migration Lager', 0.33, 0.046, 'beer1')"
        )
        db.version = 1
    }
}

class MigrationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbFile = File(context.cacheDir, "migration-test.db")

    @BeforeTest
    fun createVersion1DatabaseWithData() {
        seedVersion1Database(dbFile)
    }

    @AfterTest
    fun cleanup() {
        dbFile.delete()
    }

    @Test
    fun migratesVersion1DataToCurrentSchema() {
        // Opening with the schema-aware driver runs all .sqm migrations
        AndroidSqliteDriver(
            schema = BeerDatabase.Schema,
            context = context,
            name = dbFile.absolutePath,
            factory = RequerySQLiteOpenHelperFactory(),
        ).use { driver ->
            val db = BeerDatabase(driver)

            // Data survived
            val records = db.drinkRecordQueries.selectByTime(0, 100000).executeAsList()
            assertEquals(1, records.size)
            assertEquals("Migration Lager", records.first().name)
            val library = db.drinkLibraryQueries.selectAll().executeAsList()
            assertEquals(1, library.size)

            // Schema is current and consistent
            assertEquals(
                BeerDatabase.Schema.version,
                driver.executeQuery(
                    null, "PRAGMA user_version",
                    { c -> c.next(); app.cash.sqldelight.db.QueryResult.Value(c.getLong(0)) }, 0
                ).value
            )
            val fkViolations = driver.executeQuery(
                null, "PRAGMA foreign_key_check",
                { c -> app.cash.sqldelight.db.QueryResult.Value(c.next().value) }, 0
            ).value
            assertTrue(!fkViolations, "foreign_key_check returned rows")

            // Migrated columns exist and queries touching them work
            db.drinkRecordQueries.selectLatestDrinks(5).executeAsList()
            db.mixedDrinkQueries.getMixedDrinks().executeAsList()
        }
    }
}
