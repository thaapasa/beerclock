package fi.tuska.beerclock.screens

import androidx.navigation3.runtime.NavKey
import fi.tuska.beerclock.drinks.Category
import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.drinkDef
import fi.tuska.beerclock.drinks.mix.MixedDrink
import fi.tuska.beerclock.drinks.mix.MixedDrinkInfo
import fi.tuska.beerclock.drinks.mix.MixedDrinkItem
import fi.tuska.beerclock.images.DrinkImage
import fi.tuska.beerclock.screens.statistics.StatisticsPeriodType
import kotlinx.datetime.LocalDate
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Clock

/**
 * Successor to the Voyager-era ScreenParcelizationTest: every destination
 * must round-trip through the explicit polymorphic serializers module, or
 * back-stack persistence breaks (on iOS there is no reflection fallback, so
 * a missing registration fails at runtime).
 */
class DestinationSerializationTest {

    private val json = Json { serializersModule = navSerializersModule }

    /** Serialize through the NavKey base type, like the nav back stack does. */
    private fun roundTrip(destination: Destination): Destination {
        val serializer = PolymorphicSerializer(NavKey::class)
        val encoded = json.encodeToString(serializer, destination)
        return json.decodeFromString(serializer, encoded) as Destination
    }

    private val testDrink = drinkDef(
        category = Category.COCKTAILS,
        name = "Pangalaktinen kurlauspommi",
        image = DrinkImage.ABSINTHE_1,
        abvPercentage = 68.3
    )

    @Test
    fun shouldSerializeSingletonDestinations() {
        listOf(
            Destination.Home,
            Destination.Disclosure,
            Destination.Settings,
            Destination.About,
            Destination.MixedDrinks,
        ).forEach { destination ->
            assertSame(destination, roundTrip(destination))
        }
    }

    @Test
    fun shouldSerializeHistoryDestination() {
        val date = LocalDate(2021, 5, 14)
        val restored = roundTrip(
            Destination.History(date, initialDailyGaugeValue = 3.5, initialBacGaugeValue = 1.2)
        ) as Destination.History
        assertEquals(date, restored.startDate)
        assertEquals(3.5, restored.initialDailyGaugeValue)
        assertEquals(0.0, restored.initialWeeklyGaugeValue)
        assertEquals(1.2, restored.initialBacGaugeValue)
    }

    @Test
    fun shouldSerializeStatisticsDestination() {
        val date = LocalDate(2021, 5, 14)
        val restored = roundTrip(
            Destination.Statistics(StatisticsPeriodType.MONTH, date)
        ) as Destination.Statistics
        assertEquals(StatisticsPeriodType.MONTH, restored.periodType)
        assertEquals(date, restored.periodDate)
        // requestedPeriod() itself needs Koin (DrinkTimeService), so it is
        // not exercised here
    }

    @Test
    fun shouldDropStatisticsPreviousData() {
        // previousData is display-only seed data; like the old ToNullParceler,
        // it must not be persisted
        val original = Destination.Statistics(
            StatisticsPeriodType.WEEK,
            LocalDate(2021, 5, 14),
        )
        val restored = roundTrip(original) as Destination.Statistics
        assertNull(restored.previousData)
    }

    @Test
    fun shouldSerializeAddDrinkDestination() {
        val date = LocalDate(2021, 5, 14)
        val restored = roundTrip(Destination.AddDrink(date, proto = testDrink))
            as Destination.AddDrink
        assertEquals(date, restored.date)
        assertEquals("Pangalaktinen kurlauspommi", restored.proto?.name)
        assertEquals(DrinkImage.ABSINTHE_1, restored.proto?.image)
        assertEquals(68.3, restored.proto?.abvPercentage)
        assertEquals(Category.COCKTAILS, restored.proto?.category)
    }

    @Test
    fun shouldSerializeEditDrinkDestination() {
        val time = Clock.System.now()
        val restored = roundTrip(
            Destination.EditDrink(DrinkRecordInfo(id = 28, time = time, info = testDrink))
        ) as Destination.EditDrink
        assertEquals(28, restored.drink.id)
        // Instant is stored as epoch millis; sub-millisecond precision is
        // not preserved
        assertEquals(time.toEpochMilliseconds(), restored.drink.time.toEpochMilliseconds())
        assertEquals(testDrink.name, restored.drink.name)
    }

    @Test
    fun shouldSerializeEditDrinkInfoDestination() {
        val original = DrinkInfo(id = 14, info = testDrink)
        val restored = roundTrip(
            Destination.EditDrinkInfo(original, requester = "abc123")
        ) as Destination.EditDrinkInfo
        assertEquals(14, restored.drink.id)
        assertEquals(testDrink.name, restored.drink.name)
        assertEquals(original, restored.drink)
        assertEquals("abc123", restored.requester)
    }

    @Test
    fun shouldSerializeNewDrinkSearchDestination() {
        val date = LocalDate(2021, 5, 14)
        val restored = roundTrip(Destination.NewDrinkSearch(date)) as Destination.NewDrinkSearch
        assertEquals(date, restored.date)
    }

    @Test
    fun shouldSerializeDrinkLibraryDestination() {
        val restored = roundTrip(Destination.DrinkLibrary(Category.SPIRITS))
            as Destination.DrinkLibrary
        assertEquals(Category.SPIRITS, restored.initialCategory)
    }

    @Test
    fun shouldSerializeCreateDrinkInfoDestination() {
        val restored = roundTrip(Destination.CreateDrinkInfo(requester = "abc123", proto = testDrink))
            as Destination.CreateDrinkInfo
        assertEquals(testDrink, restored.proto)
        assertEquals("abc123", restored.requester)
    }

    @Test
    fun shouldSerializeMixedDrinkEditorDestination() {
        val info = MixedDrinkInfo(
            name = "Punch",
            category = Category.COCKTAILS,
            instructions = "Mix and enjoy",
            image = DrinkImage.PUNCH_2
        )
        val component = MixedDrinkItem(name = "Booze", quantityCl = 50.0, abvPercentage = 38.0)
        val mix = MixedDrink(info = info, items = listOf(component))
        val restored = roundTrip(Destination.MixedDrinkEditor(proto = mix))
            as Destination.MixedDrinkEditor
        assertEquals(mix, restored.proto)
        assertEquals(50.0, restored.proto?.totalQuantityCl)
    }
}
