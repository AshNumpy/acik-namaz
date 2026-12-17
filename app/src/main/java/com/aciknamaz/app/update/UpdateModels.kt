package com.aciknamaz.app.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

const val UPDATE_ASSET_NAME = "acik-namaz.apk"
const val GITHUB_LATEST_RELEASE_URL = "https://api.github.com/repos/AshNumpy/acik-namaz/releases/latest"

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
data class GitHubAsset(
    val name: String,
    val size: Long = 0L,
    val digest: String? = null,
    @SerialName("browser_download_url") val downloadUrl: String,
)

data class AvailableUpdate(
    val versionName: String,
    val notes: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256: String?,
)

private val releaseJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

fun parseLatestRelease(
    jsonText: String,
    currentVersionName: String,
    assetName: String = UPDATE_ASSET_NAME,
): AvailableUpdate? {
    val release = releaseJson.decodeFromString(GitHubRelease.serializer(), jsonText)
    val remoteVersion = normalizeVersion(release.tagName)
    if (!isNewerVersion(remoteVersion, currentVersionName)) return null
    val asset = release.assets.firstOrNull { it.name == assetName }
        ?: throw IllegalStateException("Sürüm dosyası ($assetName) bulunamadı")
    return AvailableUpdate(
        versionName = remoteVersion,
        notes = release.body.trim(),
        downloadUrl = asset.downloadUrl,
        sizeBytes = asset.size,
        sha256 = parseSha256(asset.digest),
    )
}

fun normalizeVersion(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

fun isNewerVersion(remote: String, current: String): Boolean {
    val remoteParts = parseVersionParts(remote)
    if (remoteParts.isEmpty()) return false
    val currentParts = parseVersionParts(current)
    val count = maxOf(remoteParts.size, currentParts.size)
    for (i in 0 until count) {
        val r = remoteParts.getOrElse(i) { 0 }
        val c = currentParts.getOrElse(i) { 0 }
        if (r != c) return r > c
    }
    return false
}

private fun parseVersionParts(version: String): List<Int> {
    val core = normalizeVersion(version).substringBefore('-').substringBefore('+')
    if (core.isEmpty()) return emptyList()
    return core.split('.').map { it.toIntOrNull() ?: return emptyList() }
}

fun parseSha256(digest: String?): String? {
    val value = digest?.trim() ?: return null
    if (!value.startsWith("sha256:", ignoreCase = true)) return null
    val hash = value.substringAfter(':').trim().lowercase(Locale.US)
    return if (hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }) hash else null
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${(bytes + 1023) / 1024} KB"
}
