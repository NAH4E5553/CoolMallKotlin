package com.joker.coolmall.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.joker.coolmall.core.common.base.state.LoadMoreState
import com.joker.coolmall.core.ui.component.refresh.RefreshContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RefreshGridResizeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun gridReflowsAsContentWidthChanges() {
        var width by mutableStateOf(360.dp)
        lateinit var grid: LazyStaggeredGridState
        compose.setContent {
            grid = rememberLazyStaggeredGridState()
            Box(Modifier.requiredWidth(width).height(240.dp)) {
                RefreshContent(
                    isGrid = true,
                    listState = null,
                    gridState = grid,
                    loadMoreState = LoadMoreState.NoMore,
                    onLoadMore = {},
                    shouldTriggerLoadMore = { _, _ -> false },
                    gridContent = { items(24) { Spacer(Modifier.height(64.dp)) } },
                    content = {},
                )
            }
        }

        for ((size, columns) in listOf(360 to 2, 720 to 4, 320 to 1, 360 to 2)) {
            compose.runOnIdle { width = size.dp }
            compose.runOnIdle {
                val visibleItems = grid.layoutInfo.visibleItemsInfo
                val firstRow = visibleItems.takeWhile { it.offset.y == visibleItems.first().offset.y }
                assertEquals("Grid width $size dp", columns, firstRow.size)
            }
        }
    }
}
