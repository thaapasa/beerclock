package fi.tuska.beerclock.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalNavigator
import fi.tuska.beerclock.screens.newdrink.BasicDrinkItem
import fi.tuska.beerclock.screens.newdrink.TextListItem
import fi.tuska.beerclock.ui.composables.SwipeControl
import fi.tuska.beerclock.ui.layout.SubLayout

@Composable
fun DrinkLibraryScreen(destination: Destination.DrinkLibrary) {
    val navigator = LocalNavigator.current
    val vm = viewModel { DrinkLibraryViewModel(destination.initialCategory) }
    val strings = Strings.get()
    SubLayout(
        title = strings.library.title,
        actions = {
            IconButton(onClick = { vm.addNewDrink(navigator::push) }) {
                AppIcon.ADD_CIRCLE.icon(tint = MaterialTheme.colorScheme.primary)
            }
        },
    ) { innerPadding -> DrinkLibraryPage(innerPadding, vm) }
}


@Composable
fun DrinkLibraryPage(innerPadding: PaddingValues, vm: DrinkLibraryViewModel) {
    val navigator = LocalNavigator.current
    val searchResults by vm.libraryResults.collectAsState()
    val state = rememberLazyListState(0)

    vm.ScrollToEventItem(searchResults, state)

    Column(
        Modifier.padding(innerPadding).padding(top = 16.dp)
            .fillMaxWidth(),
    ) {
        CategoryBar(selected = vm.selectedCategory, select = vm::selectCategory)
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f)
                .clip(RoundedCornerShape(12.dp)), state = state
        ) {
            item {
                CategoryHeaderItem(item = vm.categoryHeaderInfo())
            }
            items(searchResults, key = { it.key }) { drink ->
                SwipeControl(
                    onModify = { vm.editDrink(drink, navigator::push) },
                    onDelete = { vm.deleteDrink(drink) }) {
                    BasicDrinkItem(
                        drink = drink,
                        onClick = { vm.viewDrink(drink) })
                }
            }
            item {
                TextListItem(vm.defaultDrinksInfo)
            }
        }
        vm.InfoDialog(open = navigator::push)
    }

}
