package com.joker.coolmall.core.network.service

import com.joker.coolmall.core.model.entity.OssUpload
import com.joker.coolmall.core.model.entity.User
import com.joker.coolmall.core.model.request.UpdateAvatarRequest
import com.joker.coolmall.core.model.response.NetworkResponse
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

/** Explicit authorization binds all account requests to the session that opened the editor. */
internal interface AvatarService {
    @POST("base/comm/upload")
    suspend fun uploadGrant(@Header("Authorization") session: String): NetworkResponse<OssUpload>

    @POST("user/info/updatePerson")
    suspend fun update(
        @Header("Authorization") session: String,
        @Body avatar: UpdateAvatarRequest,
    ): NetworkResponse<JsonElement>

    @GET("user/info/person")
    suspend fun profile(@Header("Authorization") session: String): NetworkResponse<User>
}
