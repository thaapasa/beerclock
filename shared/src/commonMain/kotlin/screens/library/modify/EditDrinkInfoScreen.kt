package fi.tuska.beerclock.screens.library.modify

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
fun EditDrinkInfoScreen(destination: Destination.EditDrinkInfo) {
    val navigator = LocalNavigator.current
    val vm = viewModel { EditDrinkInfoViewModel(destination.drink, destination.requester) }
    val strings = Strings.get()

    DrinkDialogLayout(title = strings.library.editDrinkTitle, saveButton = { modifier ->
        TextButton(
            enabled = !vm.isSaving && vm.isValid(),
            onClick = { vm.saveDrink(onDone = navigator::pop) },
            modifier = modifier.padding(end = 8.dp)
        ) { Text(strings.library.saveDrinkTitle) }
    }) {
        DrinkEditor(vm, showTime = false)
    }
}
