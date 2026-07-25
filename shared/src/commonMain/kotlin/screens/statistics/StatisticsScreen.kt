package fi.tuska.beerclock.screens.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.rememberTabRootViewModel
import fi.tuska.beerclock.ui.layout.MainLayout

@Composable
fun StatisticsScreen(destination: Destination.Statistics) {
    val period = destination.requestedPeriod()
    // Tab root (default period) is retained for the app's lifetime; explicit
    // periods get a per-destination ViewModel disposed on replace
    val vm = if (period == null) {
        rememberTabRootViewModel("statistics") { StatisticsViewModel(null) }
    } else {
        viewModel { StatisticsViewModel(period, destination.previousData) }
    }
    val scrollState = rememberScrollState()
    MainLayout(showTopBar = false) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).padding(16.dp).verticalScroll(scrollState)
        ) {
            StatisticsPage(vm)
        }
    }
}

@Composable
fun StatisticsPage(vm: StatisticsViewModel) {
    PeriodSelector(vm)
    Spacer(modifier = Modifier.height(8.dp))
    StatisticsTitle(vm.period)
    Spacer(modifier = Modifier.height(8.dp))
    vm.displayStatistics()?.let { stats ->
        CategoryStatisticsView(stats)
    }
}

@Composable
fun StatisticsTitle(period: StatisticsPeriod) {
    val strings = Strings.get()
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Text(
            strings.statistics.periodTitle(period),
            style = MaterialTheme.typography.titleLarge
        )
    }
}
