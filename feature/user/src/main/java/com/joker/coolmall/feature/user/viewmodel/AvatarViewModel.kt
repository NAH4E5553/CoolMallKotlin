package com.joker.coolmall.feature.user.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.joker.coolmall.core.data.repository.AvatarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
internal class AvatarViewModel @Inject constructor(private val avatars: AvatarRepository) : ViewModel() {
    private val editor = runCatching { avatars.open() }.getOrNull()
    private var previous: ByteArray? = null
    private var uploaded: String? = null

    fun current(): String? = avatars.current(requireNotNull(editor))

    suspend fun refresh(): String? = avatars.refresh(requireNotNull(editor))

    suspend fun commit(bytes: ByteArray, uri: Uri): String {
        val session = requireNotNull(editor)
        val cached = uploaded?.takeIf { previous.contentEquals(bytes) }
        val url = cached ?: avatars.upload(session, uri).also {
            previous = bytes
            uploaded = it
        }
        return avatars.commit(session, url).also {
            previous = null
            uploaded = null
        }
    }
}
