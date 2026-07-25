package fi.tuska.beerclock.screens.newdrink

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.viewmodel.compose.viewModel
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.events.DrinkRecordAddedEvent
import fi.tuska.beerclock.events.EventBus
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.LocalNavigator
import fi.tuska.beerclock.ui.composables.SwipeControl
import fi.tuska.beerclock.ui.layout.MainLayout
import kotlinx.coroutines.flow.filterIsInstance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewDrinkSearchScreen(destination: Destination.NewDrinkSearch) {
    val strings = Strings.get()
    val navigator = LocalNavigator.current
    val vm = viewModel { NewDrinkViewModel(destination.date) }
    val searchResults by vm.searchResults.collectAsState()
    val keyboardController = LocalSoftwareKeyboardController.current

    // Close this screen when a drink is recorded (only while it is topmost:
    // when the add-drink editor is open on top, this effect is not composed,
    // and the editor closes just itself — same behavior as before)
    val eventBus = remember { koinGet<EventBus>() }
    LaunchedEffect(Unit) {
        eventBus.events.filterIsInstance<DrinkRecordAddedEvent>().collect {
            navigator.pop()
        }
    }

    val query = vm.searchQuery

    MainLayout(showTopBar = false) { innerPadding ->
        // For some reason the innerPadding is too much here
        Column(modifier = Modifier.fillMaxSize()) {
            SearchBar(
                inputField = {
                    SearchBarDefaults.InputField(
                        query = query,
                        onQueryChange = { vm.searchQuery = it },
                        onSearch = { },
                        expanded = vm.active,
                        onExpandedChange = { active ->
                            vm.toggleActive(active)
                            if (!active) navigator.pop()
                        },
                        enabled = true,
                        placeholder = { Text(strings.newdrink.searchPlaceholder) },
                        leadingIcon = { IconButton(onClick = { keyboardController?.hide() }) { AppIcon.SEARCH.icon() } },
                        trailingIcon = {
                            IconButton(onClick = {
                                vm.searchQuery = ""
                                keyboardController?.hide()
                            }) { AppIcon.CLOSE.icon() }
                        },
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                expanded = vm.active,
                onExpandedChange = { active ->
                    vm.toggleActive(active)
                    if (!active) navigator.pop()
                },
            ) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item {
                        TextListItem(drink = vm.newDrinkHeaderInfo(navigator::push))
                    }
                    items(searchResults.drinks, key = { it.key }) {
                        if (it is DrinkInfo) {
                            SwipeControl(
                                onDelete = { vm.deleteDrinkInfo(it) },
                                onModify = { vm.modifyDrinkInfo(it, navigator::push) },
                            ) {
                                BasicDrinkItem(
                                    drink = it,
                                    onClick = { drink -> vm.selectDrink(drink, navigator::push) },
                                    onLongClick = { drink -> vm.editDrink(drink, navigator::push) },
                                )
                            }
                        } else {
                            BasicDrinkItem(
                                drink = it,
                                onClick = { drink -> vm.selectDrink(drink, navigator::push) },
                                onLongClick = { drink -> vm.editDrink(drink, navigator::push) },
                            )
                        }
                    }
                    if (searchResults.showEmptyWarning) {
                        item {
                            TextListItem(vm.emptyListWarningInfo())
                        }
                    }
                }
            }
            vm.DrinkInfoDialog(open = navigator::push)
        }
    }
}
