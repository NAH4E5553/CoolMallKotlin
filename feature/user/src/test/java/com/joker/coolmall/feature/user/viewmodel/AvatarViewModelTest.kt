package com.joker.coolmall.feature.user.viewmodel

import android.net.Uri
import com.joker.coolmall.core.data.repository.AvatarRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarViewModelTest {
    private val repository = mockk<AvatarRepository>()
    private val editor = mockk<AvatarRepository.Editor>()
    private val image = mockk<Uri>()
    private val bytes = byteArrayOf(1, 2, 3)
    private val url = "https://example.invalid/fixture.png"

    private fun model(): AvatarViewModel {
        every { repository.open() } returns editor
        return AvatarViewModel(repository)
    }

    @Test
    fun retriesFailedProfileUpdateWithoutReuploading() = runTest {
        val model = model()
        coEvery { repository.upload(editor, image) } returns url
        coEvery { repository.commit(editor, url) } throws IllegalStateException() andThen url
        assertTrue(runCatching { model.commit(bytes, image) }.exceptionOrNull() is IllegalStateException)
        assertEquals(url, model.commit(bytes.copyOf(), image))
        coVerify(exactly = 1) { repository.upload(editor, image) }
    }

    @Test
    fun cancellationDuringUploadNeverEditsTheProfile() = runTest {
        val model = model()
        coEvery { repository.upload(editor, image) } throws CancellationException()
        assertTrue(runCatching { model.commit(bytes, image) }.exceptionOrNull() is CancellationException)
        coVerify(exactly = 0) { repository.commit(any(), any()) }
    }
}
