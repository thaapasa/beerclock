package fi.tuska.beerclock.screens.statistics

import fi.tuska.beerclock.drinks.DrinkTimeService
import fi.tuska.beerclock.util.CommonParcelable
import fi.tuska.beerclock.util.CommonParcelize
import fi.tuska.beerclock.util.CommonTypeParceler
import fi.tuska.beerclock.util.CommonIgnoredOnParcel
import fi.tuska.beerclock.util.LocalDateParceler
import fi.tuska.beerclock.util.OneMonth
import fi.tuska.beerclock.util.OneWeek
import fi.tuska.beerclock.util.OneYear
import fi.tuska.beerclock.util.TimeInterval
import fi.tuska.beerclock.util.toWeekOfYear
import fi.tuska.beerclock.util.zeroPad
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

enum class StatisticsPeriodType {
    YEAR, MONTH, WEEK
}

/** Reconstructs a period from its (type, date) form used in navigation keys. */
fun StatisticsPeriod(type: StatisticsPeriodType, date: LocalDate): StatisticsPeriod = when (type) {
    StatisticsPeriodType.YEAR -> StatisticsYear(date)
    StatisticsPeriodType.MONTH -> StatisticsMonth(date)
    StatisticsPeriodType.WEEK -> StatisticsWeek(date)
}

abstract class StatisticsPeriod(
    val date: LocalDate,
    val period: StatisticsPeriodType,
) : CommonParcelable {
    abstract val range: TimeInterval
    open fun toYear() = StatisticsYear(date)
    open fun toMonth() = StatisticsMonth(date)
    open fun toWeek() = StatisticsWeek(date)
    abstract fun next(): StatisticsPeriod
    abstract fun prev(): StatisticsPeriod
    override fun equals(other: Any?): Boolean =
        other != null && other is StatisticsPeriod && period == other.period && date == other.date

    override fun hashCode(): Int {
        return period.hashCode() * 31 + date.hashCode()
    }
}


@CommonParcelize
class StatisticsYear(
    @CommonTypeParceler<LocalDate, LocalDateParceler>()
    private val yearDate: LocalDate,
) :
    StatisticsPeriod(yearDate, period = StatisticsPeriodType.YEAR) {
    @CommonIgnoredOnParcel
    val year = date.year
    @CommonIgnoredOnParcel
    override val range = DrinkTimeService().intervalOfYear(year)

    override fun toYear() = this
    override fun toString() = "Year $year"
    override fun next() = StatisticsYear(date.plus(OneYear))
    override fun prev() = StatisticsYear(date.minus(OneYear))
}

@CommonParcelize
class StatisticsMonth(
    @CommonTypeParceler<LocalDate, LocalDateParceler>()
    private val monthDate: LocalDate,
) :
    StatisticsPeriod(
        monthDate,
        period = StatisticsPeriodType.MONTH,
    ) {
    @CommonIgnoredOnParcel
    val year = date.year
    @CommonIgnoredOnParcel
    val month = date.month
    @CommonIgnoredOnParcel
    override val range = DrinkTimeService().intervalOfMonth(year, month)

    override fun toMonth() = this
    override fun toString() = "Month $year/${(month.ordinal + 1).zeroPad(2)}"
    override fun next() = StatisticsMonth(date.plus(OneMonth))
    override fun prev() = StatisticsMonth(date.minus(OneMonth))
}

@CommonParcelize
class StatisticsWeek(
    @CommonTypeParceler<LocalDate, LocalDateParceler>()
    private val weekDate: LocalDate,
) :
    StatisticsPeriod(
        weekDate,
        period = StatisticsPeriodType.WEEK,
    ) {
    @CommonIgnoredOnParcel
    val weekOfYear = date.toWeekOfYear()
    @CommonIgnoredOnParcel
    override val range = DrinkTimeService().intervalOfWeek(weekOfYear)

    override fun toWeek() = this
    override fun toString() = "Week ${weekOfYear.year}-${weekOfYear.weekNumber.zeroPad(2)}"
    override fun next() = StatisticsWeek(date.plus(OneWeek))
    override fun prev() = StatisticsWeek(date.minus(OneWeek))
}
