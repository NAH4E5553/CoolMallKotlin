package com.joker.coolmall.core.network.service

import android.net.Uri
import com.joker.coolmall.core.model.entity.OssUpload
import com.joker.coolmall.core.model.entity.TencentCredentials
import com.joker.coolmall.core.model.entity.User
import com.joker.coolmall.core.model.request.UpdateAvatarRequest
import com.joker.coolmall.core.model.response.NetworkResponse
import com.joker.coolmall.core.network.datasource.avatar.AvatarNetworkDataSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AvatarSessionTest {
    private val api = mockk<AvatarService>()
    private val storage = mockk<FileUploadService>()
    private val source = AvatarNetworkDataSource(api, storage)
    private val session = "account-fixture"
    private val image = mockk<Uri>()
    private val endpoint = "https://example.invalid/avatars"
    private val photo = "$endpoint/photo.png"

    @Test
    fun anAccountHttp401IsRecognizedBeforeStorageUpload() = runBlocking {
        coEvery { api.uploadGrant(session) } throws httpFailure(401)
        coEvery { api.update(session, UpdateAvatarRequest(photo)) } throws httpFailure(401)
        coEvery { api.profile(session) } throws httpFailure(401)

        assertRejected { source.upload(session, image) }
        assertRejected { source.update(session, photo) }
        assertRejected { source.profile(session) }
        coVerify(exactly = 0) { storage.uploadImageToTencent(any(), any(), any(), any(), any()) }
    }

    @Test
    fun anAccountBusiness401IsRecognized() = runBlocking {
        coEvery { api.profile(session) } returns NetworkResponse<User>(code = 401)

        assertRejected { source.profile(session) }
    }

    @Test
    fun storage401RemainsAnUploadErrorAndTheSameSessionMayRetry() = runBlocking {
        coEvery { api.uploadGrant(session) } returns NetworkResponse(
            data = OssUpload(TencentCredentials("id-fixture", "key-fixture", "upload-fixture"), url = endpoint),
        )
        coEvery { storage.uploadImageToTencent(image, endpoint, "id-fixture", "key-fixture", "upload-fixture") } returns
            NetworkResponse(code = 401) andThen NetworkResponse(data = photo)

        val failure = runCatching { source.upload(session, image) }.exceptionOrNull()
        assertEquals(IllegalStateException::class.java, failure?.javaClass)
        assertEquals(photo, source.upload(session, image))
    }

    @Test
    fun otherFailuresAndCancellationArePreserved() = runBlocking {
        val http = httpFailure(500)
        val cancelled = CancellationException()
        coEvery { api.profile(session) } throws http andThenThrows cancelled

        assertSame(http, runCatching { source.profile(session) }.exceptionOrNull())
        assertSame(cancelled, runCatching { source.profile(session) }.exceptionOrNull())
    }

    private suspend fun assertRejected(action: suspend () -> Unit) {
        assertTrue(runCatching { action() }.exceptionOrNull() is AvatarNetworkDataSource.SessionRejected)
    }

    private fun httpFailure(code: Int): HttpException = HttpException(
        Response.error<Unit>(code, """{"code":"$code"}""".toResponseBody()),
    )
}
