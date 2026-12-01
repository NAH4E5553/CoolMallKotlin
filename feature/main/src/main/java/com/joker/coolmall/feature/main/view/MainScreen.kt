@file:Suppress("ktlint:standard:function-naming")

package com.joker.coolmall.feature.main.view

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.joker.coolmall.feature.main.component.MainNavigationScaffold
import com.joker.coolmall.feature.main.model.TopLevelDestination
import com.joker.coolmall.navigation.main.MainRoutes
import kotlinx.coroutines.launch

/**
 * 主界面路由入口
 *
 * @param sharedTransitionScope 共享转场作用域
 * @param animatedContentScope 动画内容作用域
 * @author Joker.X
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun MainRoute(
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null,
) {
    MainScreen(
        sharedTransitionScope = sharedTransitionScope,
        animatedContentScope = animatedContentScope,
    )
}

/**
 * 主界面
 * 包含自适应导航栏和四个主要页面（首页、分类、购物车、我的）
 *
 * @param sharedTransitionScope 共享转场作用域
 * @param animatedContentScope 动画内容作用域
 * @author Joker.X
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun MainScreen(
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null,
) {
    // 协程作用域
    val scope = rememberCoroutineScope()
    val destinations = TopLevelDestination.entries

    // 创建分页器状态
    val pageState = rememberPagerState(
        initialPage = 0,
    ) {
        destinations.size
    }

    MainNavigationScaffold(
        currentPageIndex = pageState.currentPage,
        onNavigateToDestination = { index ->
            if (index != pageState.currentPage) {
                scope.launch { pageState.scrollToPage(index) }
            }
        },
    ) {
        MainScreenContentView(
            pageState = pageState,
            sharedTransitionScope = sharedTransitionScope,
            animatedContentScope = animatedContentScope,
        )
    }
}

/**
 * 主界面内容视图
 *
 * @param pageState 分页器状态
 * @param sharedTransitionScope 共享转场作用域
 * @param animatedContentScope 动画内容作用域
 * @author Joker.X
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MainScreenContentView(
    pageState: PagerState,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null,
) {
    HorizontalPager(
        state = pageState,
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
    ) { page: Int ->
        when (TopLevelDestination.entries[page]) {
            TopLevelDestination.HOME -> HomeRoute(
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope,
            )

            TopLevelDestination.CATEGORY -> CategoryRoute()

            TopLevelDestination.CART -> CartRoute(navKey = MainRoutes.Cart())

            TopLevelDestination.ME -> MeRoute(
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope,
            )
        }
    }
}
