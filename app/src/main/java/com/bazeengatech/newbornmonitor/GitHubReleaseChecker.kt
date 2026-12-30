package com.bazeengatech.newbornmonitor

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class AvailableAppUpdate(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val releaseNotes: String?
)

internal object GitHubReleaseChecker {
    private const val RELEASES_API_URL =
        "https://api.github.com/repos/CalvoM/NewBornMonitor/releases/latest"
    private const val APK_ASSET_NAME = "app-release.apk"

    private val json = Json { ignoreUnknownKeys = true }

    fun fetchLatestRelease(): AvailableAppUpdate? {
        val connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "NewbornMonitor Android")
        }

        try {
            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("GitHub release check returned HTTP $responseCode")
            }

            val release = connection.inputStream.bufferedReader().use { reader ->
                json.decodeFromString<GitHubReleasePayload>(reader.readText())
            }
            val versionCode = release.tagName.toAndroidVersionCode() ?: return null
            val apkUrl = release.assets
                .firstOrNull { it.name == APK_ASSET_NAME }
                ?.browserDownloadUrl
                ?: return null

            return AvailableAppUpdate(
                versionName = release.tagName.removePrefix("v"),
                versionCode = versionCode,
                apkUrl = apkUrl,
                releaseNotes = release.body?.trim()?.takeIf(String::isNotEmpty)
            )
        } finally {
            connection.disconnect()
        }
    }
}

internal fun String.toAndroidVersionCode(): Int? {
    val match = Regex("""^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$""")
        .matchEntire(this)
        ?: return null

    val major = match.groupValues[1].toLongOrNull() ?: return null
    val minor = match.groupValues[2].toLongOrNull() ?: return null
    val patch = match.groupValues[3].toLongOrNull() ?: return null
    if (major > 2_147 || minor > 999 || patch > 999) return null

    val versionCode = major * 1_000_000L + minor * 1_000L + patch
    if (versionCode !in 1..Int.MAX_VALUE.toLong()) return null
    return versionCode.toInt()
}

@Serializable
private data class GitHubReleasePayload(
    @SerialName("tag_name") val tagName: String,
    val body: String? = null,
    val assets: List<GitHubReleaseAsset> = emptyList()
)

@Serializable
private data class GitHubReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String
)
