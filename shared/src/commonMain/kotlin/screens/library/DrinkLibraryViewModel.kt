package fi.tuska.beerclock.screens.library

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.drinks.Category
import fi.tuska.beerclock.drinks.DrinkDetails
import fi.tuska.beerclock.drinks.DrinkDetailsFromEditor
import fi.tuska.beerclock.drinks.DrinkInfo
import fi.tuska.beerclock.drinks.DrinkNote
import fi.tuska.beerclock.drinks.DrinkService
import fi.tuska.beerclock.images.AppIcon
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.screens.Destination
import fi.tuska.beerclock.screens.newdrink.TextListInfo
import fi.tuska.beerclock.ui.composables.SnackbarViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import fi.tuska.beerclock.ui.composables.launch
import kotlin.time.Clock

private val logger = getLogger("DrinkLibraryViewModel")


@OptIn(ExperimentalCoroutinesApi::class)
class DrinkLibraryViewModel(
    initialCategory: Category? = null,
    private val drinks: DrinkService = koinGet(),
    private val editResults: LibraryEditResults = koinGet(),
) : SnackbarViewModel() {
    var selectedCategory by mutableStateOf<Category?>(initialCategory)
        private set

    private var viewingDrink by mutableStateOf<DrinkInfo?>(null)
    private var scrollToItemId by mutableStateOf<Long?>(null)

    init {
        // Result from a pushed drink info editor: jump to the saved drink's
        // category and scroll to it (this ViewModel survives beneath the
        // editor destination)
        launch {
            editResults.results.filterNotNull().collect { result ->
                selectedCategory = result.drink.category
                scrollToItemId = result.drink.id
                if (result is LibraryEditResult.Added) {
                    showDrinkAdded(result.drink)
                }
                editResults.clear(result)
            }
        }
    }

    fun categoryHeaderInfo(): CategoryHeaderInfo {
        val cat = selectedCategory
        return CategoryHeaderInfo(
            cat,
            Strings.get().drink.categoryName(cat)
        )
    }

    // Lazily, not WhileSubscribed: the screen is not composed while an editor
    // is pushed on top, and ScrollToEventItem consumes its scroll target
    // against the first list it sees on return — with a timed-out shared
    // flow that was the stale pre-edit list, scrolling to the item's old
    // position (and a renamed/recategorized item's index had changed)
    val libraryResults: StateFlow<List<DrinkInfo>> =
        snapshotFlow { selectedCategory }
            .flatMapLatest {
                drinks.flowDrinksForCategories(it)
            }.stateIn(
                scope = viewModelScope,
                initialValue = listOf(),
                started = SharingStarted.Lazily
            )

    @Composable
    fun ScrollToEventItem(resultList: List<DrinkInfo>, state: LazyListState) {
        val scrollId = scrollToItemId
        // Keep resultList here also because we will probably get the event first, when
        // the results have not yet been loaded. This will re-trigger this code when
        // the results have been loaded, and keep trying to scroll until a matching event
        // has been found.
        LaunchedEffect(scrollId, resultList) {
            if (scrollId == null) return@LaunchedEffect
            val index = resultList.indexOfFirst { it.id == scrollId }
            if (index < 0) return@LaunchedEffect
            // Wait for a layout pass: right after returning from the editor
            // the restored list has not measured yet, and an empty layoutInfo
            // would make a perfectly visible item look off-screen
            snapshotFlow { state.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() }
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo.firstOrNull { it.key == resultList[index].key }
            val fullyVisible = visible != null &&
                visible.offset >= info.viewportStartOffset &&
                visible.offset + visible.size <= info.viewportEndOffset
            if (!fullyVisible) {
                logger.info("Scrolling to item $scrollId at index $index (+1)")
                // +1 because the list has a header row before the results
                state.animateScrollToItem(index + 1)
            }
            scrollToItemId = null
        }
    }

    val drinkDetails: StateFlow<DrinkDetails?> =
        snapshotFlow { viewingDrink }.flatMapLatest { drinks.flowDrinkDetails(it) }.stateIn(
            scope = viewModelScope,
            initialValue = null,
            started = SharingStarted.WhileSubscribed(5_000)
        )


    val drinkNotes: StateFlow<List<DrinkNote>> =
        snapshotFlow { viewingDrink }.flatMapLatest { drinks.flowDrinkNotes(it) }.stateIn(
            scope = viewModelScope,
            initialValue = emptyList(),
            started = SharingStarted.WhileSubscribed(5_000)
        )

    fun selectCategory(category: Category?) {
        logger.info("Selecting category $category")
        selectedCategory = category
    }

    fun addExampleDrinks() {
        launch {
            drinks.addExampleDrinks()
            showMessage(Strings.get().library.defaultDrinksAdded)
        }
    }

    // Navigation is a UI concern: the open callback comes from the screen
    // per call, so this ViewModel never holds a stale back stack (ARCH-08b)
    fun addNewDrink(open: (Destination) -> Unit) {
        this.viewingDrink = null
        logger.info("Adding new drink")
        open(Destination.CreateDrinkInfo(proto = selectedCategory?.toBasicDrinkInfo()))
    }

    fun viewDrink(drink: DrinkInfo) {
        this.viewingDrink = drink
    }

    fun editDrink(drink: DrinkInfo, open: (Destination) -> Unit) {
        logger.info("Editing drink $drink")
        this.viewingDrink = null
        open(Destination.EditDrinkInfo(drink))
    }

    fun deleteDrink(drink: DrinkInfo) {
        launch {
            drinks.deleteDrinkInfoById(drink.id)
            showDrinkDeleted(drink)
        }
    }

    private fun showDrinkAdded(drink: DrinkInfo) {
        val strings = Strings.get()
        showWithAction(
            strings.library.drinkAdded(drink),
            strings.remove
        ) {
            drinks.deleteDrinkInfoById(drink.id)
            logger.info("Deleted $drink")
        }
    }

    private fun showDrinkDeleted(drink: DrinkInfo) {
        val strings = Strings.get()
        showWithAction(strings.library.drinkDeleted(drink), strings.cancel) {
            val restored = drinks.insertDrinkInfo(
                DrinkDetailsFromEditor.fromBasicInfo(drink, Clock.System.now())
            )
            logger.info("Restored $restored to db")
        }
    }

    val defaultDrinksInfo = TextListInfo(
        key = "default-drinks",
        name = Strings.get().library.addDefaultDrinks,
        icon = AppIcon.DRINK,
        onClick = this::addExampleDrinks,
    )

    private fun closeView() {
        this.viewingDrink = null
    }

    @Composable
    fun InfoDialog(open: (Destination) -> Unit) {
        val viewDrink = viewingDrink
        val details by drinkDetails.collectAsState()
        val notes by drinkNotes.collectAsState()
        if (viewDrink != null) {
            DrinkItemInfoDialog(
                viewDrink,
                details,
                notes,
                onClose = this::closeView,
                onModify = { editDrink(it, open) },
                onDelete = this::deleteDrink
            )
        }
    }
}
