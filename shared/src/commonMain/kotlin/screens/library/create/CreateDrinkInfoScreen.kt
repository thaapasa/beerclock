package fi.tuska.beerclock.screens.library.create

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
fun CreateDrinkInfoScreen(destination: Destination.CreateDrinkInfo) {
    val navigator = LocalNavigator.current
    val vm = viewModel { CreateDrinkInfoViewModel(destination.requester, destination.proto) }
    val strings = Strings.get()

    DrinkDialogLayout(title = strings.library.newDrinkTitle, saveButton = { modifier ->
        TextButton(
            enabled = !vm.isSaving && vm.isValid(),
            onClick = { vm.saveDrink(onDone = navigator::pop) },
            modifier = modifier.padding(end = 8.dp)
        ) { Text(strings.library.saveDrinkTitle) }
    }) {
        DrinkEditor(vm, showTime = false)
    }
}
