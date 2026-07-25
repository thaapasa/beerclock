package fi.tuska.beerclock.ui.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fi.tuska.beerclock.drinks.Category
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalNavigator


@Composable
fun ColumnScope.MainMenuContent(onNavigate: (select: Destination) -> Unit) {
    DropdownMenuItem(
        leadingIcon = { AppIcon.SETTINGS.icon() },
        onClick = { onNavigate(Destination.Settings) },
        text = { Text(Strings.get().menu.settings) }
    )
    DropdownMenuItem(
        leadingIcon = { AppIcon.DRINK.icon() },
        onClick = { onNavigate(Destination.DrinkLibrary(Category.BEERS)) },
        text = { Text(Strings.get().menu.drinkLibrary) }
    )
    DropdownMenuItem(
        leadingIcon = { AppIcon.EXPERIMENT.icon() },
        onClick = { onNavigate(Destination.MixedDrinks) },
        text = { Text(Strings.get().menu.mixedDrinkCalculator) }
    )
    HorizontalDivider(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
    DropdownMenuItem(
        leadingIcon = { AppIcon.INFO.icon() },
        onClick = { onNavigate(Destination.About) },
        text = { Text(Strings.get().menu.about) }
    )
    DropdownMenuItem(
        leadingIcon = { AppIcon.CONTRACT.icon() },
        onClick = { onNavigate(Destination.Disclosure) },
        text = { Text(Strings.get().menu.disclosure) }
    )
}

@Composable
fun MainMenuButton() {
    val strings = Strings.get()
    val navigator = LocalNavigator.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.wrapContentSize(Alignment.TopStart)) {
        IconButton(onClick = { expanded = !expanded }) {
            Icon(
                painter = AppIcon.MENU.painter(),
                contentDescription = strings.menu.menu,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            MainMenuContent(onNavigate = { navigator.push(it) })
        }
    }
}
