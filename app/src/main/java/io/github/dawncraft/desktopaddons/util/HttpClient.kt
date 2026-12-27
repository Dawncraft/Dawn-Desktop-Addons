package io.github.dawncraft.desktopaddons.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

internal class HttpException(val status: Int, val content: String) : IOException("HTTP $status")

internal suspend fun <T> apiCall(block: () -> T): Result<T> = withContext(Dispatchers.IO) {
    runCatching(block)
}

internal val apiJson = Json { ignoreUnknownKeys = true }
private val jsonType = "application/json; charset=utf-8".toMediaType()
internal lateinit var httpClient: OkHttpClient
    private set

internal fun initHttpClient(context: Context) {
    httpClient = OkHttpClient.Builder()
        .cache(Cache(context.cacheDir, 10L * 1024 * 1024))
        .build()
}

internal inline fun <reified T> Json.encodeToRequestBody(value: T): RequestBody =
    encodeToString(value).toRequestBody(jsonType)

internal inline fun <reified T> OkHttpClient.getJson(url: String): T =
    apiJson.decodeFromString(executeForText(Request.Builder().url(url).build()))

internal fun OkHttpClient.executeForText(request: Request): String =
    newCall(request).execute().use { response ->
        val content = response.body.string()
        if (!response.isSuccessful) throw HttpException(response.code, content)
        content
    }
