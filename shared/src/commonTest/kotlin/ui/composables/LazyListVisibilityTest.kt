package fi.tuska.beerclock.ui.composables

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LazyListVisibilityTest {

    private class FakeItem(
        override val index: Int,
        override val key: Any,
        override val offset: Int,
        override val size: Int,
    ) : LazyListItemInfo {
        override val contentType: Any? = null
    }

    private class FakeLayoutInfo(
        override val visibleItemsInfo: List<LazyListItemInfo>,
        override val viewportStartOffset: Int = 0,
        override val viewportEndOffset: Int = 1000,
    ) : LazyListLayoutInfo {
        override val totalItemsCount: Int = visibleItemsInfo.size
        override val viewportSize: IntSize = IntSize(400, viewportEndOffset - viewportStartOffset)
        override val orientation: Orientation = Orientation.Vertical
        override val reverseLayout: Boolean = false
        override val beforeContentPadding: Int = 0
        override val afterContentPadding: Int = 0
        override val mainAxisItemSpacing: Int = 0
    }

    @Test
    fun itemNotLaidOutIsNotVisible() {
        val info = FakeLayoutInfo(listOf(FakeItem(0, "a", 0, 100)))
        assertFalse(info.isItemFullyVisible("b"))
    }

    @Test
    fun itemInsideViewportIsFullyVisible() {
        val info = FakeLayoutInfo(listOf(FakeItem(0, "a", 100, 100)))
        assertTrue(info.isItemFullyVisible("a"))
    }

    @Test
    fun itemExactlyAtViewportBoundsIsFullyVisible() {
        val info = FakeLayoutInfo(listOf(FakeItem(0, "a", 0, 1000)))
        assertTrue(info.isItemFullyVisible("a"))
    }

    @Test
    fun itemClippedAtBottomIsNotFullyVisible() {
        val info = FakeLayoutInfo(listOf(FakeItem(0, "a", 950, 100)))
        assertFalse(info.isItemFullyVisible("a"))
    }

    @Test
    fun itemClippedAtTopIsNotFullyVisible() {
        // Scrolled list: the first visible item starts above the viewport
        val info = FakeLayoutInfo(listOf(FakeItem(0, "a", -50, 100)))
        assertFalse(info.isItemFullyVisible("a"))
    }
}
