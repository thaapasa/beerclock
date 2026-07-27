package fi.tuska.beerclock.screens

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import fi.tuska.beerclock.drinks.BasicDrinkInfo
import fi.tuska.beerclock.drinks.Category
import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.drinks.DrinkRecordInfo
import fi.tuska.beerclock.drinks.mix.MixedDrink
import fi.tuska.beerclock.screens.statistics.StatisticsData
import fi.tuska.beerclock.screens.statistics.StatisticsPeriod
import fi.tuska.beerclock.screens.statistics.StatisticsPeriodType
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/**
 * Navigation 3 destination keys. Serializable so the back stack survives
 * process death. Every subclass must be registered in the polymorphic
 * serializers module below — destination keys are serialized through the
 * NavKey base type, and iOS has no reflection-based fallback.
 *
 * Saved state can outlive an app update (task restored from recents after
 * the package was replaced), so a field added to an existing destination
 * must have a default value — decoding pre-update state would otherwise
 * crash on the missing field.
 */
@Serializable
sealed interface Destination : NavKey {

    @Serializable
    data object Home : Destination

    @Serializable
    data object Disclosure : Destination

    @Serializable
    data object Settings : Destination

    @Serializable
    data object About : Destination

    @Serializable
    data object MixedDrinks : Destination

    @Serializable
    data class History(
        val startDate: LocalDate? = null,
        /** Seed for the gauges so they don't flash empty when changing days. */
        val initialDailyGaugeValue: Double = 0.0,
        val initialWeeklyGaugeValue: Double = 0.0,
        val initialBacGaugeValue: Double = 0.0,
    ) : Destination

    @Serializable
    data class Statistics(
        val periodType: StatisticsPeriodType? = null,
        val periodDate: LocalDate? = null,
        /**
         * Already-loaded data shown while the new period loads, so the graph
         * doesn't flash empty. Deliberately not persisted (the old screen
         * dropped it with ToNullParceler).
         */
        @Transient val previousData: StatisticsData? = null,
    ) : Destination {
        constructor(period: StatisticsPeriod, previousData: StatisticsData? = null) :
            this(period.period, period.date, previousData)

        /** The requested period, or null for the tab root's default period. */
        fun requestedPeriod(): StatisticsPeriod? =
            periodType?.let { StatisticsPeriod(it, requireNotNull(periodDate)) }
    }

    @Serializable
    data class NewDrinkSearch(
        /**
         * Suggested drinking date for new drinks (given from history screen
         * when recording drinks to past dates).
         */
        val date: LocalDate? = null,
    ) : Destination

    @Serializable
    data class AddDrink(
        val date: LocalDate? = null,
        val proto: BasicDrinkInfo? = null,
    ) : Destination

    @Serializable
    data class EditDrink(val drink: DrinkRecordInfo) : Destination

    @Serializable
    data class DrinkLibrary(val initialCategory: Category? = null) : Destination

    @Serializable
    data class CreateDrinkInfo(
        /**
         * [LibraryEditResults] token of the opener; the save result carries it
         * back. Defaulted only for decode tolerance (see class comment) — a
         * restored "" matches no live consumer and the result goes unhandled.
         */
        val requester: String = "",
        val proto: BasicDrinkInfo? = null,
    ) : Destination

    @Serializable
    data class EditDrinkInfo(
        val drink: DrinkInfo,
        /** [LibraryEditResults] token of the opener; see [CreateDrinkInfo.requester]. */
        val requester: String = "",
    ) : Destination

    @Serializable
    data class MixedDrinkEditor(val proto: MixedDrink? = null) : Destination
}

internal val navSerializersModule = SerializersModule {
    polymorphic(NavKey::class) {
        subclass(Destination.Home::class)
        subclass(Destination.Disclosure::class)
        subclass(Destination.Settings::class)
        subclass(Destination.About::class)
        subclass(Destination.MixedDrinks::class)
        subclass(Destination.History::class)
        subclass(Destination.Statistics::class)
        subclass(Destination.NewDrinkSearch::class)
        subclass(Destination.AddDrink::class)
        subclass(Destination.EditDrink::class)
        subclass(Destination.DrinkLibrary::class)
        subclass(Destination.CreateDrinkInfo::class)
        subclass(Destination.EditDrinkInfo::class)
        subclass(Destination.MixedDrinkEditor::class)
    }
}

/** Back-stack persistence configuration for rememberNavBackStack. */
val navSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = navSerializersModule
}
