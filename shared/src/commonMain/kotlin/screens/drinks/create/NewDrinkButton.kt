package fi.tuska.beerclock.screens.drinks.create

import androidx.compose.foundation.layout.size
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalNavigator
import kotlinx.datetime.LocalDate

@Composable
fun NewDrinkButton() {
    val strings = Strings.get()
    val navigator = LocalNavigator.current
    LargeFloatingActionButton(onClick = {
        navigator.push(Destination.NewDrinkSearch())
    }) {
        Icon(
            painter = AppIcon.BEER.painter(),
            contentDescription = strings.drinkDialog.createTitle,
            modifier = Modifier.size(36.dp)
        )
    }
}

@Composable
fun AddDrinkToDateButton(
    date: LocalDate,
) {
    val strings = Strings.get()
    val navigator = LocalNavigator.current
    FloatingActionButton(onClick = {
        navigator.push(Destination.NewDrinkSearch(date))
    }) {
        Icon(
            painter = AppIcon.ADD_CIRCLE.painter(),
            contentDescription = strings.drinkDialog.createTitle,
            modifier = Modifier.size(36.dp)
        )
    }
}
