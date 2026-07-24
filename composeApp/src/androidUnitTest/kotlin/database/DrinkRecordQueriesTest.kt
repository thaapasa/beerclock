package fi.tuska.beerclock.database

import fi.tuska.beerclock.testutil.withTestDatabase
import kotlin.test.Test
import kotlin.test.assertEquals

class DrinkRecordQueriesTest {

    private fun BeerDatabase.addDrink(name: String, time: Long) {
        drinkRecordQueries.insert(
            time = time,
            producer = "Brewery",
            name = name,
            rating = null,
            note = null,
            category = "BEERS",
            quantityLiters = 0.33,
            abv = 0.046,
            image = "beer1",
        )
    }

    /**
     * Regression test for BUG-04: "latest drinks" must be ordered by each
     * distinct drink's most recent occurrence. With DISTINCT + ORDER BY time,
     * SQLite ordered groups by an arbitrary member row.
     */
    @Test
    fun latestDrinksAreOrderedByMostRecentOccurrence() = withTestDatabase { db ->
        db.addDrink("Lager", time = 100)
        db.addDrink("Stout", time = 150)
        db.addDrink("Lager", time = 200)

        val latest = db.drinkRecordQueries.selectLatestDrinks(10).executeAsList()
        assertEquals(listOf("Lager", "Stout"), latest.map { it.name })
    }

    @Test
    fun latestDrinksDeduplicatesRepeatedDrinks() = withTestDatabase { db ->
        repeat(5) { db.addDrink("Lager", time = 100L + it) }
        db.addDrink("Stout", time = 50)

        val latest = db.drinkRecordQueries.selectLatestDrinks(10).executeAsList()
        assertEquals(listOf("Lager", "Stout"), latest.map { it.name })
        assertEquals(2, latest.size)
    }

    @Test
    fun latestDrinksRespectsLimit() = withTestDatabase { db ->
        db.addDrink("A", 1)
        db.addDrink("B", 2)
        db.addDrink("C", 3)
        assertEquals(2, db.drinkRecordQueries.selectLatestDrinks(2).executeAsList().size)
    }
}
