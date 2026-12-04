package com.joker.coolmall.core.data.repository

import android.net.Uri
import com.joker.coolmall.core.data.state.AppState
import com.joker.coolmall.core.model.entity.Auth
import com.joker.coolmall.core.model.entity.User
import com.joker.coolmall.core.network.datasource.avatar.AvatarNetworkDataSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarAccountTest {
    @Test
    fun rejectedAvatarUpdateClearsItsActiveAccount() = runTest {
        val authStore = mockk<AuthStoreRepository>(relaxUnitFun = true)
        val profileStore = mockk<UserInfoStoreRepository>(relaxUnitFun = true)
        val account = AppState(authStore, profileStore, mockk<UserInfoRepository>(), backgroundScope)
        val auth = Auth(token = "first-fixture")
        account.updateUserState(auth, User(id = 18))
        val network = mockk<AvatarNetworkDataSource>()
        val photos = AvatarRepository(account, network)
        val editor = photos.open()
        val url = "https://example.invalid/photo.png"
        coEvery { network.update(auth.token, url) } throws AvatarNetworkDataSource.SessionRejected()

        val outcome = runCatching { photos.commit(editor, url) }

        assertTrue(outcome.exceptionOrNull() is AvatarRepository.SessionExpired)
        assertFalse(account.isLoggedIn.value)
        assertNull(account.auth.value)
        assertNull(account.userInfo.value)
        coVerify(exactly = 1) { authStore.clearAuth() }
        coVerify(exactly = 1) { profileStore.clearUserInfo() }
        coVerify(exactly = 0) { network.profile(any()) }
    }

    @Test
    fun lateAvatarRejectionPreservesAReplacementSession() = runTest {
        val authStore = mockk<AuthStoreRepository>(relaxUnitFun = true)
        val profileStore = mockk<UserInfoStoreRepository>(relaxUnitFun = true)
        val account = AppState(authStore, profileStore, mockk<UserInfoRepository>(), backgroundScope)
        val auth = Auth(token = "first-fixture")
        val replacement = Auth(token = "replacement-fixture")
        val user = User(id = 18)
        account.updateUserState(auth, user)
        val network = mockk<AvatarNetworkDataSource>()
        val photos = AvatarRepository(account, network)
        val editor = photos.open()
        val started = CompletableDeferred<Unit>()
        val rejected = CompletableDeferred<Unit>()
        coEvery { network.profile(auth.token) } coAnswers {
            started.complete(Unit)
            rejected.await()
            throw AvatarNetworkDataSource.SessionRejected()
        }

        val request = async { runCatching { photos.refresh(editor) } }
        started.await()
        account.updateUserState(replacement, user)
        rejected.complete(Unit)

        assertTrue(request.await().exceptionOrNull() is AvatarRepository.SessionUnavailable)
        assertTrue(account.isLoggedIn.value)
        assertSame(replacement, account.auth.value)
        assertEquals(user, account.userInfo.value)
        coVerify(exactly = 0) { authStore.clearAuth() }
        coVerify(exactly = 0) { profileStore.clearUserInfo() }
    }

    @Test
    fun loginAgainWithSameUserRejectsTheOldUpload() = runTest {
        val account = mockk<AppState>()
        val auth = MutableStateFlow<Auth?>(Auth(token = "local-fixture", createdAt = 1))
        every { account.auth } returns auth
        every { account.userId } returns MutableStateFlow(18)
        every { account.isLoggedIn } returns MutableStateFlow(true)
        val uri = mockk<Uri>()
        val network = mockk<AvatarNetworkDataSource>()
        val photos = AvatarRepository(account, network)
        val editor = photos.open()
        coEvery { network.upload(any(), uri) } coAnswers {
            auth.value = Auth(token = "new-fixture", createdAt = 2)
            "https://example.invalid/photo.png"
        }
        val outcome = runCatching { photos.upload(editor, uri) }
        assertTrue(outcome.exceptionOrNull() is IllegalStateException)
        coVerify(exactly = 0) { network.update(any(), any()) }
    }

    @Test
    fun profileMismatchDoesNotPublishAnUnconfirmedPhoto() = runTest {
        val account = mockk<AppState>()
        every { account.auth } returns MutableStateFlow(Auth(token = "local-fixture"))
        every { account.userId } returns MutableStateFlow(18)
        every { account.isLoggedIn } returns MutableStateFlow(true)
        val network = mockk<AvatarNetworkDataSource>()
        val url = "https://example.invalid/updated.png"
        coEvery { network.update(any(), url) } returns Unit
        coEvery { network.profile(any()) } returns User(id = 18, avatarUrl = null)
        val photos = AvatarRepository(account, network)
        assertTrue(runCatching { photos.commit(photos.open(), url) }.isFailure)
        coVerify(exactly = 0) { account.updateSessionProfile(any(), any()) }
    }
}
