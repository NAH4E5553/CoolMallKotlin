package com.joker.coolmall.core.network.datasource.avatar

import android.net.Uri
import com.joker.coolmall.core.model.entity.User
import com.joker.coolmall.core.model.request.UpdateAvatarRequest
import com.joker.coolmall.core.model.response.NetworkResponse
import com.joker.coolmall.core.network.service.AvatarService
import com.joker.coolmall.core.network.service.FileUploadService
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import javax.inject.Inject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.HttpException

class AvatarNetworkDataSource @Inject internal constructor(
    private val api: AvatarService,
    private val uploads: FileUploadService,
) {
    /** The account API rejected a session. Storage credentials are checked separately. */
    class SessionRejected : IllegalStateException("Avatar account session was rejected")

    suspend fun upload(token: String, image: Uri): String {
        val grant = accountRequest { api.uploadGrant(token) }
        check(grant.isSucceeded) { "Avatar upload grant failed (code ${grant.code})" }
        val data = checkNotNull(grant.data) { "Avatar upload grant is empty" }
        val endpoint = data.url?.trimEnd('/')
        check(endpoint?.toHttpUrlOrNull()?.isHttps == true) { "Avatar upload grant requires an HTTPS endpoint" }
        val credentials = checkNotNull(data.credentials) { "Avatar upload credentials are missing" }
        val secretId = credentials.tmpSecretId
        val secretKey = credentials.tmpSecretKey
        val sessionToken = credentials.sessionToken
        check(!secretId.isNullOrBlank() && !secretKey.isNullOrBlank() && !sessionToken.isNullOrBlank()) {
            "Avatar upload credentials are incomplete"
        }
        val response = uploads.uploadImageToTencent(
            image,
            endpoint,
            secretId,
            secretKey,
            sessionToken,
        )
        check(response.isSucceeded) { "Avatar upload failed (code ${response.code})" }
        return checkNotNull(response.data) { "Avatar upload did not return a URL" }
    }

    suspend fun update(token: String, url: String) {
        val result = accountRequest { api.update(token, UpdateAvatarRequest(url)) }
        check(result.isSucceeded) { "Avatar update failed (code ${result.code})" }
    }

    suspend fun profile(token: String): User {
        val result = accountRequest { api.profile(token) }
        check(result.isSucceeded) { "Avatar profile refresh failed (code ${result.code})" }
        return checkNotNull(result.data) { "Avatar profile response is empty" }
    }

    private suspend fun <T> accountRequest(request: suspend () -> NetworkResponse<T>): NetworkResponse<T> {
        val response = try {
            request()
        } catch (failure: HttpException) {
            if (failure.code() != HTTP_UNAUTHORIZED) throw failure
            failure.response()?.errorBody()?.close()
            throw SessionRejected()
        }
        if (response.code == HTTP_UNAUTHORIZED) throw SessionRejected()
        return response
    }
}
