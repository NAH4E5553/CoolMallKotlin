package com.joker.coolmall.feature.user.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.joker.coolmall.core.data.repository.AvatarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
internal class AvatarViewModel @Inject constructor(private val avatars: AvatarRepository) : ViewModel() {
    private val editor = try {
        avatars.open()
    } catch (_: AvatarRepository.SessionUnavailable) {
        null
    }
    private var uploaded: Pair<ByteArray, String>? = null

    private fun activeEditor(): AvatarRepository.Editor = editor ?: throw AvatarRepository.SessionUnavailable()

    fun current(): String? = avatars.current(activeEditor())

    suspend fun refresh(): String? = avatars.refresh(activeEditor())

    suspend fun commit(bytes: ByteArray, uri: Uri): String {
        val session = activeEditor()
        val cachedUrl = uploaded?.takeIf { it.first.contentEquals(bytes) }?.second
        val url = cachedUrl ?: avatars.upload(session, uri).also { uploaded = bytes to it }
        return avatars.commit(session, url).also { uploaded = null }
    }
}
