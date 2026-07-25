package fi.tuska.beerclock.screens.statistics

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalNavigator
import fi.tuska.beerclock.ui.components.SegmentDivider
import fi.tuska.beerclock.ui.components.SegmentedButton

@Composable
fun PeriodSelector(vm: StatisticsViewModel) {
    val strings = Strings.get()
    val navigator = LocalNavigator.current
    val show = { destination: Destination.Statistics -> navigator.replace(destination) }
    SegmentedButton {
        AppIcon.CHEVRON_LEFT.iconButton(
            contentDescription = strings.history.prevDay,
            modifier = Modifier.padding(start = 8.dp, end = 4.dp)
        ) { show(vm.prevDestination()) }
        SegmentDivider()
        YearTitle(
            vm.asYear(),
            selected = vm.period.period == StatisticsPeriodType.YEAR,
            modifier = Modifier.weight(1f),
            onSelect = { show(vm.destinationFor(it)) }
        )
        SegmentDivider()
        MonthTitle(
            vm.asMonth(),
            selected = vm.period.period == StatisticsPeriodType.MONTH,
            modifier = Modifier.weight(1.33f),
            onSelect = { show(vm.destinationFor(it)) }
        )
        SegmentDivider()
        WeekTitle(
            vm.asWeek(),
            selected = vm.period.period == StatisticsPeriodType.WEEK,
            modifier = Modifier.weight(1f),
            onSelect = { show(vm.destinationFor(it)) }
        )
        SegmentDivider()
        AppIcon.CHEVRON_RIGHT.iconButton(
            contentDescription = strings.history.nextDay,
            modifier = Modifier.padding(start = 4.dp, end = 8.dp)
        ) { show(vm.nextDestination()) }
    }
}
