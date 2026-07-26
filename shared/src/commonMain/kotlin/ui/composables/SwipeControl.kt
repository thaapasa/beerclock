package fi.tuska.beerclock.ui.composables

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fi.tuska.beerclock.images.AppIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeControl(
    onDelete: () -> Unit,
    onModify: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    val currentModify by rememberUpdatedState(onModify)
    val currentDelete by rememberUpdatedState(onDelete)
    // Stable lambda: onDismiss keys a LaunchedEffect inside SwipeToDismissBox,
    // and it must not restart (and re-fire) while the box sits dismissed.
    // (The old confirmValueChange veto approach fired several times per
    // gesture — one swipe pushed the same editor destination repeatedly.)
    val onDismiss: (SwipeToDismissBoxValue) -> Unit = remember {
        { value ->
            scope.launch {
                // Snap back BEFORE the action: modify navigates away at once,
                // and a state still saved as dismissed would re-fire onDismiss
                // when this screen is restored. The row stays in the list
                // (delete is reversible via the undo snackbar).
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> currentModify()
                    SwipeToDismissBoxValue.EndToStart -> currentDelete()
                    SwipeToDismissBoxValue.Settled -> {}
                }
            }
        }
    }
    SwipeToDismissBox(
        state = dismissState,
        onDismiss = onDismiss,
        enableDismissFromEndToStart = true,
        enableDismissFromStartToEnd = true,
        backgroundContent = {
            val direction = dismissState.dismissDirection

            val bgColor by animateColorAsState(
                targetValue = when (dismissState.targetValue) {
                    SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.surface
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                }
            )
            val iconColor = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onPrimaryContainer
            }
            val appIcon = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> AppIcon.DELETE
                else -> AppIcon.EDIT
            }
            val alignment = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            }
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(bgColor),
                contentAlignment = alignment
            ) {
                appIcon.icon(
                    tint = iconColor,
                    modifier = Modifier.padding(24.dp)
                        .fillMaxHeight()
                )
            }
        },
        content = content
    )
}
