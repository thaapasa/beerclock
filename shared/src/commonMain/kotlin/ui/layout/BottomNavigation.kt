package fi.tuska.beerclock.ui.layout

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination

data class BottomNavigationItem(
    val label: String,
    val icon: AppIcon,
    val destination: Destination,
)

fun bottomNavigationItems(): List<BottomNavigationItem> {
    val strings = Strings.get()
    return listOf(
        BottomNavigationItem(
            label = strings.menu.today,
            icon = AppIcon.DRINK,
            destination = Destination.Home,
        ),
        BottomNavigationItem(
            label = strings.menu.history,
            icon = AppIcon.HISTORY,
            destination = Destination.History(),
        ),
        BottomNavigationItem(
            label = strings.menu.statistics,
            icon = AppIcon.GRAPH,
            destination = Destination.Statistics(),
        ),
    )
}

@Composable
fun BottomNavigationBar(current: NavKey, onNavigate: (destination: Destination) -> Unit) {
    return NavigationBar {
        bottomNavigationItems().forEachIndexed { _, item ->
            NavigationBarItem(
                // Class-based match so e.g. any History day highlights the
                // History tab (same behavior as Voyager's class-based keys)
                selected = item.destination::class == current::class,
                label = { Text(item.label) },
                icon = {
                    Icon(
                        painter = item.icon.painter(),
                        contentDescription = item.label
                    )
                },
                onClick = {
                    onNavigate(item.destination)
                }
            )
        }
    }
}
