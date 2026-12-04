package com.joker.coolmall.core.data.repository

import android.net.Uri
import com.joker.coolmall.core.data.state.AppState
import com.joker.coolmall.core.model.entity.Auth
import com.joker.coolmall.core.network.datasource.avatar.AvatarNetworkDataSource
import javax.inject.Inject

/** An editor stays bound to its opening session, including during upload and profile refresh. */
class AvatarRepository @Inject constructor(
    private val accounts: AppState,
    private val network: AvatarNetworkDataSource,
) {
    class Editor internal constructor(internal val accountId: Long, internal val auth: Auth)

    /** The editor cannot continue after logout or a change of account. */
    class SessionUnavailable : IllegalStateException("Avatar editing session is no longer active")

    /** The account API rejected the editor's session and it was cleared. */
    class SessionExpired : IllegalStateException("Avatar editing session has expired")

    fun open(): Editor {
        val auth = accounts.auth.value ?: throw SessionUnavailable()
        return Editor(accounts.userId.value, auth).also(::verify)
    }

    fun current(editor: Editor): String? {
        verify(editor)
        return accounts.userInfo.value?.avatarUrl
    }

    private fun verify(editor: Editor) {
        if (editor.accountId <= 0 || !accounts.isLoggedIn.value ||
            accounts.userId.value != editor.accountId || accounts.auth.value !== editor.auth
        ) {
            throw SessionUnavailable()
        }
    }

    suspend fun refresh(editor: Editor): String? = withSession(editor) {
        val profile = network.profile(editor.auth.token)
        check(profile.id == editor.accountId)
        accounts.updateSessionProfile(editor.auth, profile)
        profile.avatarUrl
    }

    suspend fun upload(editor: Editor, image: Uri): String = withSession(editor) {
        network.upload(editor.auth.token, image).also { verify(editor) }
    }

    suspend fun commit(editor: Editor, url: String): String = withSession(editor) {
        network.update(editor.auth.token, url)
        verify(editor)
        val profile = network.profile(editor.auth.token)
        verify(editor)
        check(profile.id == editor.accountId && profile.avatarUrl == url)
        accounts.updateSessionProfile(editor.auth, profile)
        url
    }

    private suspend fun <T> withSession(editor: Editor, action: suspend () -> T): T {
        verify(editor)
        return try {
            action()
        } catch (_: AvatarNetworkDataSource.SessionRejected) {
            if (accounts.expireSession(editor.auth)) throw SessionExpired()
            throw SessionUnavailable()
        }
    }
}
