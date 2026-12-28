package io.github.dawncraft.desktopaddons.api

import io.github.dawncraft.desktopaddons.data.AppInfo
import io.github.dawncraft.desktopaddons.util.apiCall
import io.github.dawncraft.desktopaddons.util.formatUtcDateTime
import io.github.dawncraft.desktopaddons.util.getJson
import io.github.dawncraft.desktopaddons.util.httpClient
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.concurrent.atomic.AtomicBoolean

object UpdateApi {
    sealed interface Result {
        data class Success(val appInfo: AppInfo, val fromCache: Boolean) : Result
        data object Busy : Result
        data object Error : Result
    }

    private val isChecking = AtomicBoolean(false)
    @Volatile
    private var cache: AppInfo? = null

    suspend fun checkUpdate(useCache: Boolean): Result {
        if (useCache) {
            cache?.let { return Result.Success(it, fromCache = true) }
        }
        if (!isChecking.compareAndSet(false, true)) {
            return Result.Busy
        }
        return try {
            val info = fetchLatestRelease()
            if (info != null) {
                cache = info
                Result.Success(info, fromCache = false)
            } else {
                Result.Error
            }
        } finally {
            isChecking.set(false)
        }
    }

    @Serializable
    private data class Release(
        val name: String,
        val body: String? = null,
        @SerialName("published_at") val publishedAt: String,
        @SerialName("html_url") val htmlUrl: String,
        val assets: List<Asset> = emptyList(),
    )

    @Serializable
    private data class Asset(val size: Long = 0L)

    private suspend fun fetchLatestRelease(): AppInfo? = apiCall {
        val release = httpClient.getJson<Release>("https://api.github.com/repos/Dawncraft/Dawn-Desktop-Addons/releases/latest")
        AppInfo(
            version = release.name.removePrefix("v"),
            message = release.body.orEmpty(),
            releaseTime = release.publishedAt.formatUtcDateTime(),
            size = release.assets.firstOrNull()?.size ?: 0L,
            downloadUrl = release.htmlUrl,
        )
    }.getOrNull()
}
