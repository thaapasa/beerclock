package fi.tuska.beerclock.database

import fi.tuska.beerclock.testutil.withTestDatabase
import kotlin.test.Test
import kotlin.test.assertEquals

class MixedDrinkQueriesTest {

    /**
     * Regression test for BUG-10: components must come back in `ord` order.
     * Rows are inserted in reverse order so rowid order differs from ord order.
     */
    @Test
    fun mixComponentsAreOrderedByOrd() = withTestDatabase { db ->
        val q = db.mixedDrinkQueries
        q.insertMixedDrink(name = "Gin Tonic", instructions = null, category = null, image = "gt")
        val mixId = q.lastInsertedId().executeAsOne()

        q.insertDrinkComponent(mixId = mixId, ord = 2, name = "Tonic", quantityLiters = 0.15, abvPercentage = 0.0)
        q.insertDrinkComponent(mixId = mixId, ord = 1, name = "Gin", quantityLiters = 0.04, abvPercentage = 0.4)
        q.insertDrinkComponent(mixId = mixId, ord = 3, name = "Lime", quantityLiters = 0.01, abvPercentage = 0.0)

        val components = q.getMixComponents(mixId).executeAsList()
        assertEquals(listOf("Gin", "Tonic", "Lime"), components.map { it.name })
    }

    /**
     * BUG-06 companion: with foreign keys enabled on the connection (as the
     * production drivers now configure), deleting a mix cascades to its
     * components instead of leaving orphans.
     */
    @Test
    fun deletingMixCascadesToComponents() = withTestDatabase { db ->
        val q = db.mixedDrinkQueries
        q.insertMixedDrink(name = "Gin Tonic", instructions = null, category = null, image = "gt")
        val mixId = q.lastInsertedId().executeAsOne()
        q.insertDrinkComponent(mixId = mixId, ord = 1, name = "Gin", quantityLiters = 0.04, abvPercentage = 0.4)
        q.insertDrinkComponent(mixId = mixId, ord = 2, name = "Tonic", quantityLiters = 0.15, abvPercentage = 0.0)

        q.deleteMixedDrink(mixId)

        assertEquals(emptyList(), q.getMixComponents(mixId).executeAsList())
    }
}
