package io.github.dawncraft.desktopaddons.api

import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.util.HttpException
import io.github.dawncraft.desktopaddons.util.apiJson
import io.github.dawncraft.desktopaddons.util.encodeToRequestBody
import io.github.dawncraft.desktopaddons.util.executeForText
import io.github.dawncraft.desktopaddons.util.httpClient
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.Request
import okhttp3.RequestBody
import java.io.IOException

@Serializable
internal data class ApiResponse(
    val code: Int,
    val msg: String = "",
    val data: JsonElement? = null,
) {
    inline fun <reified T> requireData(): T {
        if (code != 0 || data == null) throw IOException(msg)
        return apiJson.decodeFromJsonElement(data)
    }
}

internal object DawnApi {
    private const val BASE_URL = "https://api.dawncraft.cc/"

    @Serializable
    private data class Credentials(val username: String, val password: String)

    @Serializable
    private data class Token(val token: String)

    @Synchronized
    fun login(username: String, password: String): Int {
        val body = apiJson.encodeToRequestBody(Credentials(username, password))
        val response = request("login", currentToken(), body)
        if (response.code == 0) {
            AppStorage.setToken(response.requireData<Token>().token)
            AppStorage.username = username
        }
        return response.code
    }

    @Synchronized
    fun logout() {
        try {
            httpClient.executeForText(buildRequest("logout", currentToken()))
        } finally {
            AppStorage.removeToken()
        }
    }

    fun call(path: String, body: RequestBody? = null): ApiResponse =
        request(path, currentToken(), body)

    @Synchronized
    private fun currentToken(): String? {
        if (AppStorage.needRefresh()) {
            val refreshed = runCatching {
                request("user/refreshToken", AppStorage.getToken(), RequestBody.EMPTY).requireData<Token>()
            }.getOrNull()
            if (refreshed != null) AppStorage.setToken(refreshed.token)
        }
        return AppStorage.getToken()
    }

    @Synchronized
    private fun invalidateToken(token: String) {
        if (AppStorage.getToken() == token) AppStorage.removeToken()
    }

    private fun request(path: String, token: String?, body: RequestBody?): ApiResponse {
        val content = try {
            httpClient.executeForText(buildRequest(path, token, body))
        } catch (e: HttpException) {
            if (e.status == 401 && token != null) invalidateToken(token)
            val error = runCatching { apiJson.decodeFromString<ApiResponse>(e.content) }.getOrNull()
            return error?.takeIf { it.code != 0 } ?: throw e
        }
        return apiJson.decodeFromString(content)
    }

    private fun buildRequest(path: String, token: String?, body: RequestBody? = null): Request =
        Request.Builder().url(BASE_URL + path).apply {
            if (token != null) header("Authorization", "Bearer $token")
            if (body != null) post(body)
        }.build()
}
