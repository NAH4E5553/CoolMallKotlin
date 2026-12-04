package com.joker.coolmall.core.network.datasource.avatar

import android.net.Uri
import com.joker.coolmall.core.model.entity.User
import com.joker.coolmall.core.model.request.UpdateAvatarRequest
import com.joker.coolmall.core.network.di.FileUploadQualifier
import com.joker.coolmall.core.network.service.AvatarService
import com.joker.coolmall.core.network.service.FileUploadService
import javax.inject.Inject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/** Uses the upload client so that neither signing grants nor profile payloads enter HTTP diagnostics. */
class AvatarNetworkDataSource @Inject constructor(
    retrofit: Retrofit,
    @FileUploadQualifier client: OkHttpClient,
    private val uploads: FileUploadService,
) {
    private val api = retrofit.newBuilder().client(client).build().create(AvatarService::class.java)

    suspend fun upload(token: String, image: Uri): String {
        val grant = api.uploadGrant(token)
        check(grant.isSucceeded)
        val data = requireNotNull(grant.data)
        val endpoint = requireNotNull(data.url).trimEnd('/')
        require(endpoint.toHttpUrl().isHttps)
        val credentials = requireNotNull(data.credentials)
        val response = uploads.uploadImageToTencent(
            image,
            endpoint,
            requireNotNull(credentials.tmpSecretId),
            requireNotNull(credentials.tmpSecretKey),
            requireNotNull(credentials.sessionToken),
        )
        check(response.isSucceeded)
        return requireNotNull(response.data)
    }

    suspend fun update(token: String, url: String) {
        check(api.update(token, UpdateAvatarRequest(url)).isSucceeded)
    }

    suspend fun profile(token: String): User {
        val result = api.profile(token)
        check(result.isSucceeded)
        return requireNotNull(result.data)
    }
}
