package com.joker.coolmall.feature.user.view

import com.joker.coolmall.core.data.repository.AvatarRepository
import io.flutter.plugin.common.MethodChannel
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarCallTest {
    @Test
    fun closingAnActiveCallRepliesAndPreservesCancellation() = runTest {
        val reply = mockk<MethodChannel.Result>(relaxUnitFun = true)
        val call = launch(start = CoroutineStart.UNDISPATCHED) {
            respondToAvatarCall(reply, onSessionExpired = { error("Unexpected expiry") }) { awaitCancellation() }
        }

        call.cancelAndJoin()

        assertTrue(call.isCancelled)
        verify(exactly = 1) { reply.error("avatar_cancelled", null, null) }
        verify(exactly = 0) { reply.success(any()) }
    }

    @Test
    fun anExpiredSessionLeavesTheEditorOnce() = runTest {
        val reply = mockk<MethodChannel.Result>(relaxUnitFun = true)
        var attemptsToClose = 0

        respondToAvatarCall(reply, onSessionExpired = { attemptsToClose++ }) {
            throw AvatarRepository.SessionExpired()
        }

        assertEquals(1, attemptsToClose)
        verify(exactly = 1) { reply.error("avatar_session_expired", null, null) }
        verify(exactly = 0) { reply.error("avatar_failed", null, null) }
    }

    @Test
    fun aRejectedSessionUsesItsOwnChannelError() = runTest {
        val reply = mockk<MethodChannel.Result>(relaxUnitFun = true)

        respondToAvatarCall(reply, onSessionExpired = { error("Unexpected expiry") }) {
            throw AvatarRepository.SessionUnavailable()
        }

        verify(exactly = 1) { reply.error("avatar_session_unavailable", null, null) }
        verify(exactly = 0) { reply.error("avatar_failed", null, null) }
    }
}
