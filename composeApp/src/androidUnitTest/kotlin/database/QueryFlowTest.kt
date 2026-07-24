package fi.tuska.beerclock.database

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class QueryFlowTest {

    /**
     * ARCH-03 wiring check: SQLDelight query flows must re-emit when the
     * underlying table changes through a generated mutation query.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun queryFlowReEmitsOnTableChange() = runTest {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            BeerDatabase.Schema.create(driver)
            val db = BeerDatabase(driver)
            val dispatcher = UnconfinedTestDispatcher(testScheduler)

            val emissions = mutableListOf<Int>()
            val collector = launch(dispatcher) {
                db.drinkRecordQueries.selectByTime(0, 1000)
                    .asFlow()
                    .mapToList(dispatcher)
                    .take(2)
                    .toList()
                    .forEach { emissions.add(it.size) }
            }

            db.drinkRecordQueries.insert(
                time = 100,
                producer = "Brewery",
                name = "Lager",
                rating = null,
                note = null,
                category = null,
                quantityLiters = 0.33,
                abv = 0.046,
                image = "beer1",
            )
            collector.join()
            assertEquals(listOf(0, 1), emissions)
        }
    }
}
