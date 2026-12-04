package com.joker.coolmall.core.data.repository

import com.joker.coolmall.core.data.state.AppState
import com.joker.coolmall.core.model.entity.Auth
import com.joker.coolmall.core.model.entity.User
import com.joker.coolmall.core.model.response.NetworkResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppStateSessionTest {
    private val authStore = mockk<AuthStoreRepository>(relaxUnitFun = true)
    private val profileStore = mockk<UserInfoStoreRepository>(relaxUnitFun = true)
    private val profileRepository = mockk<UserInfoRepository>()
    private val firstAuth = Auth(token = "first-fixture", expire = 3600)
    private val profile = User(id = 7, nickName = "Fixture")

    @Test
    fun concurrentRejectionsClearTheRestoredSessionOnce() = runTest {
        coEvery { authStore.getAuth() } returns firstAuth
        coEvery { authStore.isLoggedIn() } returns true
        coEvery { profileStore.getUserInfo() } returns profile
        val state = AppState(authStore, profileStore, profileRepository, backgroundScope)
        state.initialize()
        runCurrent()
        assertTrue(state.isLoggedIn.value)
        assertSame(firstAuth, state.auth.value)
        assertEquals(profile, state.userInfo.value)

        val first = async { state.expireSession(firstAuth) }
        val duplicate = async { state.expireSession(firstAuth) }
        assertEquals(1, listOf(first.await(), duplicate.await()).count { it })
        assertFalse(state.isLoggedIn.value)
        assertNull(state.auth.value)
        assertNull(state.userInfo.value)
        assertEquals(0L, state.userId.value)
        coVerify(exactly = 1) { authStore.clearAuth() }
        coVerify(exactly = 1) { profileStore.clearUserInfo() }
    }

    @Test
    fun staleRejectionsLeaveNewLoginsAndRefreshedTokensIntact() = runTest {
        val state = AppState(authStore, profileStore, profileRepository, backgroundScope)
        val newLogin = firstAuth.copy(token = "second-fixture")
        val refreshed = newLogin.copy(token = "third-fixture")
        state.updateUserState(firstAuth, profile)
        state.updateUserState(newLogin, profile)
        assertFalse(state.expireSession(firstAuth))

        val updatedProfile = profile.copy(nickName = "Updated fixture")
        state.updateSessionProfile(newLogin, updatedProfile)
        state.updateAuth(refreshed)
        assertFalse(state.expireSession(newLogin))
        assertSame(refreshed, state.auth.value)
        assertEquals(updatedProfile, state.userInfo.value)
        assertEquals(profile.id, state.userId.value)
        coVerify { authStore.saveAuth(refreshed) }
        coVerify { profileStore.saveUserInfo(updatedProfile) }
        coVerify(exactly = 0) { authStore.clearAuth() }
        coVerify(exactly = 0) { profileStore.clearUserInfo() }

        state.logout()
        assertFalse(state.expireSession(refreshed))
        assertFalse(state.isLoggedIn.value)
        coVerify(exactly = 1) { authStore.clearAuth() }
        coVerify(exactly = 1) { profileStore.clearUserInfo() }
    }

    @Test
    fun latestProfileRefreshCancelsThePreviousRequest() = runTest {
        val state = AppState(authStore, profileStore, profileRepository, backgroundScope)
        val latest = profile.copy(nickName = "Current fixture")
        var cancelled = false
        every { profileRepository.getPersonInfo() } returnsMany listOf(
            flow {
                try {
                    awaitCancellation()
                } finally {
                    cancelled = true
                }
            },
            flowOf(NetworkResponse(data = latest)),
        )
        state.updateUserState(firstAuth, profile)
        state.refreshUserInfo()
        runCurrent()
        state.refreshUserInfo()
        runCurrent()

        assertTrue(cancelled)
        assertEquals(latest, state.userInfo.value)
        coVerify(exactly = 1) { profileStore.saveUserInfo(latest) }
    }

    @Test
    fun inFlightRefreshCannotOverwriteAConfirmedAvatar() = runTest {
        val state = AppState(authStore, profileStore, profileRepository, backgroundScope)
        val response = CompletableDeferred<User>()
        every { profileRepository.getPersonInfo() } returns flow { emit(NetworkResponse(data = response.await())) }
        state.updateUserState(firstAuth, profile)
        state.refreshUserInfo()
        runCurrent()
        val confirmed = profile.copy(avatarUrl = "https://example.invalid/confirmed.png")
        state.updateSessionProfile(firstAuth, confirmed)
        response.complete(profile.copy(nickName = "Stale fixture"))
        runCurrent()

        assertEquals(confirmed, state.userInfo.value)
    }

    @Test
    fun aLocallyExpiredSavedSessionCanBeCleared() = runTest {
        val expired = firstAuth.copy(createdAt = 1)
        coEvery { authStore.getAuth() } returns expired
        coEvery { authStore.isLoggedIn() } returns false
        val state = AppState(authStore, profileStore, profileRepository, backgroundScope)
        state.initialize()
        runCurrent()

        assertFalse(state.isLoggedIn.value)
        assertSame(expired, state.auth.value)
        assertTrue(state.expireSession(expired))
        assertNull(state.auth.value)
        coVerify(exactly = 1) { authStore.clearAuth() }
        coVerify(exactly = 1) { profileStore.clearUserInfo() }
    }
}
