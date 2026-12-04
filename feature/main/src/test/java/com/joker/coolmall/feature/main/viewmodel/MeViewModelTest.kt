package com.joker.coolmall.feature.main.viewmodel

import com.joker.coolmall.core.data.repository.FootprintRepository
import com.joker.coolmall.core.data.repository.OrderRepository
import com.joker.coolmall.core.data.state.AppState
import com.joker.coolmall.core.model.entity.Auth
import com.joker.coolmall.core.model.entity.OrderCount
import com.joker.coolmall.core.model.entity.User
import com.joker.coolmall.core.model.response.NetworkResponse
import com.joker.coolmall.core.util.toast.ToastUtils
import com.joker.coolmall.feature.main.R
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val oldSession = Auth(token = "old-fixture", expire = 3600)
    private val currentSession = MutableStateFlow<Auth?>(oldSession)
    private val loggedIn = MutableStateFlow(true)
    private val profile = MutableStateFlow<User?>(User(id = 7))
    private val state = mockk<AppState>(relaxUnitFun = true) {
        every { auth } returns currentSession
        every { isLoggedIn } returns loggedIn
        every { userInfo } returns profile
    }
    private val orders = mockk<OrderRepository>()
    private val footprints = mockk<FootprintRepository> {
        every { getRecentFootprints(8) } returns flowOf(emptyList())
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        mockkObject(ToastUtils)
        every { ToastUtils.showError(any<Int>()) } returns Unit
        every { ToastUtils.showError(any<CharSequence>()) } returns Unit
    }

    @After
    fun tearDown() {
        unmockkObject(ToastUtils)
        Dispatchers.resetMain()
    }

    @Test
    fun rejectedSessionShowsOneExpiryToastAndGuestDoesNotRequestOrders() = runTest(dispatcher) {
        every { orders.getUserOrderCount(oldSession.token) } returns flowOf(NetworkResponse(code = 401))
        coEvery { state.expireSession(oldSession) } coAnswers {
            currentSession.value = null
            loggedIn.value = false
            profile.value = null
            true
        }
        val model = MeViewModel(state, footprints, orders)
        model.getUserOrderStatistics()
        runCurrent()
        model.getUserOrderStatistics()
        runCurrent()

        assertNull(model.userInfo.value)
        verify(exactly = 1) { orders.getUserOrderCount(any()) }
        verify(exactly = 1) { ToastUtils.showError(R.string.login_expired) }
        verify(exactly = 0) { ToastUtils.showError(any<CharSequence>()) }
    }

    @Test
    fun locallyExpiredSessionDoesNotSendAnOrderRequest() = runTest(dispatcher) {
        val expired = oldSession.copy(createdAt = 1)
        currentSession.value = expired
        loggedIn.value = false
        coEvery { state.expireSession(expired) } returns true
        MeViewModel(state, footprints, orders).getUserOrderStatistics()
        runCurrent()

        coVerify(exactly = 1) { state.expireSession(expired) }
        verify(exactly = 0) { orders.getUserOrderCount(any()) }
        verify(exactly = 1) { ToastUtils.showError(R.string.login_expired) }
    }

    @Test
    fun lateRejectionIsSilentAfterRelogin() = runTest(dispatcher) {
        val response = CompletableDeferred<NetworkResponse<OrderCount>>()
        every { orders.getUserOrderCount(oldSession.token) } returns flow { emit(response.await()) }
        coEvery { state.expireSession(oldSession) } returns false
        val model = MeViewModel(state, footprints, orders)
        model.getUserOrderStatistics()
        runCurrent()
        currentSession.value = oldSession.copy(token = "new-fixture")
        response.complete(NetworkResponse(code = 401))
        runCurrent()

        coVerify(exactly = 1) { state.expireSession(oldSession) }
        verify(exactly = 0) { ToastUtils.showError(any<Int>()) }
        verify(exactly = 0) { ToastUtils.showError(any<CharSequence>()) }
    }

    @Test
    fun replacingTheOrderRequestCancelsTheOldRequestAndKeepsOtherErrors() = runTest(dispatcher) {
        var cancelled = false
        every { orders.getUserOrderCount(oldSession.token) } returnsMany listOf(
            flow {
                try {
                    awaitCancellation()
                } finally {
                    cancelled = true
                }
            },
            flowOf(NetworkResponse(code = 500, message = "Test order error")),
        )
        val model = MeViewModel(state, footprints, orders)
        model.getUserOrderStatistics()
        runCurrent()
        model.getUserOrderStatistics()
        runCurrent()

        assertTrue(cancelled)
        coVerify(exactly = 0) { state.expireSession(any()) }
        verify(exactly = 1) { ToastUtils.showError("Test order error") }
    }
}
