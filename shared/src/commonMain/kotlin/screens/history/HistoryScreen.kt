package fi.tuska.beerclock.screens.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalNavigator
import fi.tuska.beerclock.screens.drinks.DrinkList
import fi.tuska.beerclock.screens.drinks.create.AddDrinkToDateButton
import fi.tuska.beerclock.screens.rememberTabRootViewModel
import fi.tuska.beerclock.ui.components.BacStatusCard
import fi.tuska.beerclock.ui.components.DailyBacGraph
import fi.tuska.beerclock.ui.components.DatePickerIcon
import fi.tuska.beerclock.ui.components.SegmentDivider
import fi.tuska.beerclock.ui.components.SegmentedButton
import fi.tuska.beerclock.ui.layout.MainLayout
import kotlinx.datetime.LocalDate

@Composable
fun HistoryScreen(destination: Destination.History) {
    val strings = Strings.get()
    val navigator = LocalNavigator.current

    // The tab root (no explicit date) is retained for the app's lifetime;
    // specific days get a per-destination ViewModel that is disposed when
    // the day is replaced or the tab is switched away — same lifetimes as
    // the old contentKey-based retention bridge.
    val vm = if (destination.startDate == null) {
        rememberTabRootViewModel("history") { HistoryViewModel(null) }
    } else {
        viewModel {
            HistoryViewModel(
                destination.startDate,
                initialDailyGaugeValue = destination.initialDailyGaugeValue,
                initialWeeklyGaugeValue = destination.initialWeeklyGaugeValue,
                initialBacGaugeValue = destination.initialBacGaugeValue,
            )
        }
    }

    MainLayout(showTopBar = false,
        actionButton = {
            AddDrinkToDateButton(date = vm.date)
        })
    { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            SegmentedButton {
                AppIcon.CHEVRON_LEFT.iconButton(
                    contentDescription = strings.history.prevDay,
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp)
                ) { navigator.replace(vm.prevDayDestination()) }
                SegmentDivider()
                DateTitle(vm.date)
                SegmentDivider()
                DatePickerIcon(
                    value = vm.date,
                    onValueChange = { navigator.replace(vm.destinationForDay(it)) },
                    modifier = Modifier.padding(horizontal = 4.dp),
                    title = strings.history.selectDay
                )
                SegmentDivider()
                AppIcon.CHEVRON_RIGHT.iconButton(
                    contentDescription = strings.history.nextDay,
                    modifier = Modifier.padding(start = 4.dp, end = 8.dp)
                ) { navigator.replace(vm.nextDayDestination()) }
            }
            BacStatusCard(vm, modifier = Modifier.padding(top = 16.dp))
            val bacStatus by vm.bacStatus.collectAsState()
            bacStatus?.let {
                DailyBacGraph(bac = it, modifier = Modifier.padding(top = 16.dp))
            }
            val drinks by vm.drinks.collectAsState()
            DrinkList(
                drinks.valueOrNull() ?: listOf(),
                modifier = Modifier.padding(top = 16.dp)
                    .clip(RoundedCornerShape(16.dp)),
                onModify = { navigator.push(Destination.EditDrink(it)) },
                onDelete = vm::deleteDrink,
            )
        }
    }
}

@Composable
fun RowScope.DateTitle(date: LocalDate) {
    val strings = Strings.get()
    Column(Modifier.weight(1f).align(Alignment.CenterVertically)) {
        Text(
            strings.settings.dateTitle(date),
            modifier = Modifier.align(Alignment.CenterHorizontally),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            strings.settings.weekTitle(date),
            modifier = Modifier.align(Alignment.CenterHorizontally),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
