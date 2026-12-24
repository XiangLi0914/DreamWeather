package io.github.xiangli0914.dreamweather.data.update

import io.github.xiangli0914.dreamweather.data.network.executeText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

data class AppUpdateInfo(
    val latestVersion: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val releasePageUrl: String,
)

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
)

/**
 * 纯端侧版本更新检测：直连 GitHub Releases API。
 * 仓库尚未发布任何 Release（404）或断网时静默返回 null，绝不打扰用户。
 */
class UpdateChecker(
    private val client: OkHttpClient,
    private val json: Json,
    private val repoOwner: String = "XiangLi0914",
    private val repoName: String = "DreamWeather",
) {
    suspend fun checkForUpdate(currentVersion: String): AppUpdateInfo? = runCatching {
        val url = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .build()
        val text = client.executeText(req)
        val dto = json.decodeFromString(GitHubReleaseDto.serializer(), text)
        if (dto.draft || dto.prerelease || dto.tagName.isBlank()) return@runCatching null
        if (!VersionComparator.isNewer(dto.tagName, currentVersion)) return@runCatching null

        val apkUrl = dto.assets
            .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank() }
            ?.browserDownloadUrl
        val pageUrl = dto.htmlUrl.ifBlank { "https://github.com/$repoOwner/$repoName/releases/latest" }
        AppUpdateInfo(
            latestVersion = dto.tagName.trimStart('v', 'V'),
            releaseNotes = dto.body.trim(),
            downloadUrl = apkUrl ?: pageUrl,
            releasePageUrl = pageUrl,
        )
    }.getOrNull()
}

object VersionComparator {
    /** 比较语义版本号（如 `v0.2.1` vs `0.1.0-debug`），远端更晚时返回 true。 */
    fun isNewer(remote: String, current: String): Boolean {
        val r = parse(remote)
        val c = parse(current)
        val len = maxOf(r.size, c.size)
        for (i in 0 until len) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    private fun parse(raw: String): List<Int> {
        val clean = raw.trim().trimStart('v', 'V').substringBefore('-').substringBefore('+')
        if (clean.isEmpty()) return emptyList()
        return clean.split('.').map { it.toIntOrNull() ?: 0 }
    }
}
