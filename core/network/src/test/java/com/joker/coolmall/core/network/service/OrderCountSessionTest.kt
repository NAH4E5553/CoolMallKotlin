package com.joker.coolmall.core.network.service

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.joker.coolmall.core.datastore.datasource.auth.AuthStoreDataSource
import com.joker.coolmall.core.model.entity.Auth
import com.joker.coolmall.core.network.datasource.order.OrderNetworkDataSourceImpl
import com.joker.coolmall.core.network.interceptor.AuthInterceptor
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit

class OrderCountSessionTest {
    @Test
    fun orderCountUsesItsOwnSessionAndRecognizesHttp401() = runBlocking {
        val mediaType = "application/json".toMediaType()
        val headers = mutableListOf<String?>()
        val statuses = ArrayDeque(listOf(401, 200, 500, 200))
        val authStore = object : AuthStoreDataSource {
            override fun saveAuth(auth: Auth) = Unit
            override fun getAuth(): Auth? = null
            override fun getToken(): String = "current-session-fixture"
            override fun clearAuth() = Unit
            override fun isLoggedIn(): Boolean = true
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(authStore))
            .addInterceptor { chain ->
                val request = chain.request()
                assertEquals("/app/order/info/userCount", request.url.encodedPath)
                headers.add(request.header("Authorization"))
                val status = statuses.removeFirst()
                val body = if (status == 200) {
                    """{"data":{"待付款":2},"code":1000}"""
                } else {
                    """{"code":"$status"}"""
                }
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(status)
                    .message("test response")
                    .body(body.toResponseBody(mediaType))
                    .build()
            }
            .build()
        val service = Retrofit.Builder()
            .baseUrl("https://example.invalid/app/")
            .client(client)
            .addConverterFactory(Json.asConverterFactory(mediaType))
            .build()
            .create(OrderService::class.java)
        val source = OrderNetworkDataSourceImpl(service)
        val rejected = source.getUserOrderCount("old-session-fixture")
        assertEquals(401, rejected.code)
        assertFalse(rejected.isSucceeded)
        assertEquals(2, source.getUserOrderCount("current-session-fixture").data?.pendingPayment)
        val error = runCatching { source.getUserOrderCount("current-session-fixture") }.exceptionOrNull()
        assertEquals(500, (error as? HttpException)?.code())

        val request = Request.Builder().url("https://example.invalid/app/order/info/userCount").build()
        client.newCall(request).execute().use { assertTrue(it.isSuccessful) }
        assertEquals(
            listOf(
                "old-session-fixture",
                "current-session-fixture",
                "current-session-fixture",
                "current-session-fixture",
            ),
            headers,
        )
    }
}
