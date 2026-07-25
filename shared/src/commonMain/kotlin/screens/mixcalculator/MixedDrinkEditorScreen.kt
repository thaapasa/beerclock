package fi.tuska.beerclock.screens.mixcalculator

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import fi.tuska.beerclock.drinks.mix.MixedDrink
import fi.tuska.beerclock.drinks.mix.MixedDrinkInfo
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalNavigator
import fi.tuska.beerclock.screens.drinks.DrinkDialogLayout

val emptyItem = MixedDrink(MixedDrinkInfo(name = ""), items = listOf())

@Composable
fun MixedDrinkEditorScreen(destination: Destination.MixedDrinkEditor) {
    val navigator = LocalNavigator.current
    val vm = viewModel { MixedDrinkEditorViewModel(destination.proto ?: emptyItem) }

    val strings = Strings.get()
    DrinkDialogLayout(
        title = if (vm.isNewMix) strings.mixedDrinks.newMixTitle else strings.mixedDrinks.editMixTitle,
        saveButton = { modifier ->
            TextButton(
                enabled = true,
                onClick = { vm.save(andThen = { navigator.pop() }) },
                modifier = modifier.padding(end = 8.dp)
            ) { Text(strings.drinkDialog.submit) }
        }) {
        MixedDrinkEditor(vm, onClose = { navigator.pop() })
    }
}
