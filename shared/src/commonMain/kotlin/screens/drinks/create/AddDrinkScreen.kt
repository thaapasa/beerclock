package fi.tuska.beerclock.screens.drinks.create

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalNavigator
import fi.tuska.beerclock.screens.drinks.DrinkDialogLayout
import fi.tuska.beerclock.screens.drinks.editor.DrinkEditor

@Composable
fun AddDrinkScreen(destination: Destination.AddDrink) {
    val navigator = LocalNavigator.current
    val vm = viewModel { NewDrinkViewModel(destination.proto, destination.date) }
    val strings = Strings.get()

    DrinkDialogLayout(title = strings.drinkDialog.createTitle, saveButton = { modifier ->
        TextButton(
            enabled = !vm.isSaving && vm.isValid(),
            onClick = { vm.addDrink(onDone = navigator::pop) },
            modifier = modifier.padding(end = 8.dp)
        ) { Text(strings.drinkDialog.submit) }
    }) {
        DrinkEditor(vm)
    }
}
