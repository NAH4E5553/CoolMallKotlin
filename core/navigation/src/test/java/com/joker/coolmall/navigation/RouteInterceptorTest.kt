package com.joker.coolmall.navigation

import com.joker.coolmall.core.navigation.user.UserRoutes
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteInterceptorTest {
    @Test
    fun avatarEditorRequiresLogin() {
        assertTrue(RouteInterceptor().requiresLogin(UserRoutes.Avatar))
    }
}
