package com.joker.coolmall.core.network.service

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.joker.coolmall.core.model.request.UpdateAvatarRequest
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import retrofit2.Retrofit

class AvatarServiceTest {
    @Test
    fun partialProfileUpdateUsesTheCapturedSessionAndHandlesEmptyResponseData() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val bodies = mutableListOf<String>()
        val headers = mutableListOf<String>()
        server.createContext("/user/info/updatePerson") { request ->
            bodies.add(request.requestBody.bufferedReader().use { it.readText() })
            headers.add(request.requestHeaders.getFirst("Authorization"))
            val code = if (bodies.size == 1) 1000 else 4001
            val response = """{"code":$code,"data":null}""".toByteArray()
            request.sendResponseHeaders(200, response.size.toLong())
            request.responseBody.use { it.write(response) }
        }
        server.start()
        try {
            val service = Retrofit.Builder()
                .baseUrl("http://127.0.0.1:${server.address.port}/")
                .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(AvatarService::class.java)
            val avatar = UpdateAvatarRequest("https://example.invalid/avatar.png")
            runBlocking {
                assertEquals(1000, service.update("test-session", avatar).code)
                assertFalse(service.update("test-session", avatar).isSucceeded)
            }
            assertEquals(listOf("test-session", "test-session"), headers)
            assertEquals(listOf(Json.encodeToString(avatar), Json.encodeToString(avatar)), bodies)
            assertEquals("""{"avatarUrl":"https://example.invalid/avatar.png"}""", bodies.first())
        } finally {
            server.stop(0)
        }
    }
}
