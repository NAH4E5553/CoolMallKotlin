package com.joker.coolmall.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.joker.coolmall.core.navigation.user.UserRoutes
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class BackStackNavigationControllerTest {
    @Test
    fun consecutiveAvatarNavigationsShareOneStackEntry() {
        val stack = NavBackStack<NavKey>(UserRoutes.Profile)
        val controller = createBackStackNavigationController(stack, mockk<AppNavigator>())
        val options = NavigationOptions(launchSingleTop = true)

        controller.navigateTo(UserRoutes.Avatar, options)
        controller.navigateTo(UserRoutes.Avatar, options)
        assertEquals(listOf(UserRoutes.Profile, UserRoutes.Avatar), stack.toList())

        controller.navigateBack()
        assertEquals(listOf(UserRoutes.Profile), stack.toList())
        controller.navigateTo(UserRoutes.Avatar, options)
        assertEquals(listOf(UserRoutes.Profile, UserRoutes.Avatar), stack.toList())
    }

    @Test
    fun ordinaryNavigationStillAddsStackEntries() {
        val stack = NavBackStack<NavKey>(UserRoutes.Profile)
        val controller = createBackStackNavigationController(stack, mockk<AppNavigator>())

        val addressList = UserRoutes.AddressList()
        controller.navigateTo(addressList, null)
        controller.navigateTo(addressList, null)

        assertEquals(listOf(UserRoutes.Profile, addressList, addressList), stack.toList())
    }
}
