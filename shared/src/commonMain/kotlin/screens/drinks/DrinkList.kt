package fi.tuska.beerclock.screens.drinks

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import fi.tuska.beerclock.drinks.DrinkRecordInfo

/**
 * Not lazy so it can live inside a whole-screen scrollable Column; a single
 * drinking day holds tens of drinks at most.
 */
@Composable
fun DrinkList(
    drinkList: List<DrinkRecordInfo>,
    onModify: ((drink: DrinkRecordInfo) -> Unit)? = null,
    onDelete: ((drink: DrinkRecordInfo) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        drinkList.forEach {
            key(it.key) {
                DrinkListItem(it, onModify = onModify, onDelete = onDelete)
            }
        }
    }
}
