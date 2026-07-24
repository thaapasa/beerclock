package fi.tuska.beerclock.drinks

import fi.tuska.beerclock.database.BeerDatabase
import fi.tuska.beerclock.database.toDbTime

class DrinkOperations(private val db: BeerDatabase) {
    // Multi-statement operations run in their own transaction so correctness
    // does not depend on the caller remembering to open one (BUG-11);
    // SQLDelight transactions nest safely.
    fun insertDrink(drink: DrinkDetailsFromEditor): DrinkRecordInfo = db.transactionWithResult {
        db.drinkRecordQueries.insert(
            time = drink.time.toDbTime(),
            producer = drink.producer,
            name = drink.name,
            category = drink.category?.name,
            quantityLiters = drink.quantityLiters,
            abv = drink.abv,
            image = drink.image.name,
            rating = drink.rating,
            note = drink.note,
        )
        val rowId = db.drinkRecordQueries.lastInsertedId().executeAsOne()
        db.drinkLibraryQueries.recordDrunk(
            name = drink.name,
            producer = drink.producer,
            category = drink.category?.name,
            quantityLiters = drink.quantityLiters,
            abv = drink.abv,
            image = drink.image.name,
            rating = drink.rating,
            note = drink.note,
        )
        DrinkRecordInfo.fromRecord(db.drinkRecordQueries.selectById(rowId).executeAsOne())
    }

    fun importDrink(importId: Long, drink: DrinkDetailsFromEditor) {
        db.drinkRecordQueries.import(
            importId = importId,
            producer = drink.producer,
            time = drink.time.toDbTime(),
            name = drink.name,
            category = drink.category?.name,
            quantityLiters = drink.quantityLiters,
            abv = drink.abv,
            image = drink.image.name,
            rating = drink.rating,
            note = drink.note,
        )
    }

    fun insertDrinkInfo(drink: DrinkDetailsFromEditor): DrinkInfo = db.transactionWithResult {
        db.drinkLibraryQueries.insert(
            name = drink.name,
            producer = drink.producer,
            category = drink.category?.name,
            quantityLiters = drink.quantityLiters,
            abv = drink.abv,
            image = drink.image.name,
            rating = drink.rating,
            note = drink.note,
        )
        // There is no way of getting SQLite to return the updated row id in an
        // UPSERT statement (if it updated instead of creating a new record),
        // as the sqlite-3-38 dialect does not expose RETURNING.
        // Hence, just get the id via the unique name+producer index
        val rowId = db.drinkLibraryQueries.selectIdByProducerName(
            name = drink.name,
            producer = drink.producer
        ).executeAsOne()
        DrinkInfo.fromRecord(db.drinkLibraryQueries.selectById(rowId).executeAsOne())
    }

    fun getDrinkLibrary(): List<DrinkInfo> {
        return db.drinkLibraryQueries.selectAll().executeAsList().map(DrinkInfo::fromRecord)
    }
}

