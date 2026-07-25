package fi.tuska.beerclock.events

import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.drinks.DrinkRecordInfo

open class Event

data class DrinkRecordAddedEvent(val drink: DrinkRecordInfo) : Event()
data class DrinkRecordUpdatedEvent(val drink: DrinkRecordInfo) : Event()
data class DrinkRecordDeletedEvent(val drink: DrinkRecordInfo) : Event()

data class DrinkInfoAddedEvent(val drink: DrinkInfo) : Event()
data class DrinkInfoUpdatedEvent(val drink: DrinkInfo) : Event()
data class DrinkInfoDeletedEvent(val drink: DrinkInfo) : Event()

/**
 * Drink data changed outside the normal add/update/delete flows (undo action,
 * data import); screens showing drink data should reload.
 */
class DrinksInvalidatedEvent : Event()
