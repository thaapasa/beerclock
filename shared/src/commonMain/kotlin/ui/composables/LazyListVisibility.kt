package fi.tuska.beerclock.ui.composables

import androidx.compose.foundation.lazy.LazyListLayoutInfo

/** True when the item with [key] is laid out and entirely inside the viewport. */
fun LazyListLayoutInfo.isItemFullyVisible(key: Any?): Boolean {
    val item = visibleItemsInfo.firstOrNull { it.key == key } ?: return false
    return item.offset >= viewportStartOffset &&
        item.offset + item.size <= viewportEndOffset
}
