@file:Suppress("ktlint:standard:function-naming")

package com.joker.coolmall.feature.main.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.joker.coolmall.core.designsystem.theme.AppTheme
import com.joker.coolmall.feature.main.model.TopLevelDestination

@Composable
internal fun MainNavigationScaffold(
    currentPageIndex: Int,
    onNavigateToDestination: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevelDestination.entries.forEachIndexed { index, destination ->
                val selected = index == currentPageIndex
                item(
                    selected = selected,
                    onClick = { onNavigateToDestination(index) },
                    icon = { TabLottieAnimation(destination.animationResId, selected) },
                    label = { Text(stringResource(destination.titleTextId)) },
                )
            }
        },
        content = content,
    )
}

/**
 * 导航项的 Lottie 动画
 *
 * @param animRes 动画资源ID
 * @param isSelected 是否选中
 * @author Joker.X
 */
@Composable
private fun TabLottieAnimation(animRes: Int, isSelected: Boolean) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(animRes))

    // 如果选中，播放动画；如果未选中，不播放动画但保持在初始帧
    val progress by animateLottieCompositionAsState(
        composition = composition,
        // 只有选中时才播放
        isPlaying = isSelected,
    )

    LottieAnimation(
        composition = composition,
        // 如果未选中，强制显示第一帧
        progress = { if (!isSelected) 0f else progress },
        modifier = Modifier.size(30.dp),
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, widthDp = 840, heightDp = 720)
@Composable
private fun MainNavigationPreview() {
    AppTheme {
        MainNavigationScaffold(currentPageIndex = 1, onNavigateToDestination = {}) {}
    }
}
