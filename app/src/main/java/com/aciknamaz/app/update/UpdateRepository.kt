package com.aciknamaz.app.update

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import com.aciknamaz.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class UpdateRepository(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun checkForUpdate(): Result<AvailableUpdate?> = withContext(Dispatchers.IO) {
        try {
            val body = fetchLatestReleaseJson()
            val update = try {
                parseLatestRelease(body, BuildConfig.VERSION_NAME)
            } catch (e: IllegalStateException) {
                throw e
            } catch (e: Exception) {
                throw IOException("Sürüm bilgisi okunamadı", e)
            }
            Result.success(update)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadApk(
        update: AvailableUpdate,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "acik-namaz-${update.versionName}.apk")
        val part = File(dir, target.name + ".part")
        try {
            if (!update.downloadUrl.startsWith("https://")) throw IOException("Geçersiz indirme adresi")
            val request = Request.Builder()
                .url(update.downloadUrl)
                .header("User-Agent", userAgent())
                .build()
            val digest = MessageDigest.getInstance("SHA-256")
            var total = update.sizeBytes
            var downloaded = 0L
            val response = try {
                client.newCall(request).execute()
            } catch (e: IOException) {
                throw IOException("İndirme sunucusuna ulaşılamadı", e)
            }
            response.use { res ->
                if (!res.isSuccessful) throw IOException("İndirme başarısız (HTTP ${res.code})")
                val body = res.body ?: throw IOException("Sunucudan boş yanıt geldi")
                if (body.contentLength() > 0) total = body.contentLength()
                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (total > 0) onProgress((downloaded.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            if (total > 0 && downloaded != total) throw IOException("İndirme yarım kaldı")
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            val expectedHash = update.sha256
            if (expectedHash != null && !expectedHash.equals(actualHash, ignoreCase = true)) {
                throw IOException("Dosya doğrulanamadı (SHA-256 uyuşmuyor)")
            }
            target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            onProgress(1f)
            Result.success(target)
        } catch (e: CancellationException) {
            part.delete()
            target.delete()
            throw e
        } catch (e: Exception) {
            part.delete()
            target.delete()
            Result.failure(e)
        }
    }

    fun verifyUpdateApk(file: File): String? {
        if (!file.isFile || file.length() == 0L) return "İndirilen dosya bulunamadı"
        val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            ?: return "İndirilen dosya geçerli bir APK değil"
        if (info.packageName != context.packageName) return "APK farklı bir uygulamaya ait"
        val versionCode = PackageInfoCompat.getLongVersionCode(info)
        val remoteVersionName = info.versionName
        val isNewer = versionCode > BuildConfig.VERSION_CODE.toLong() ||
            (versionCode == BuildConfig.VERSION_CODE.toLong() &&
                remoteVersionName != null &&
                isNewerVersion(remoteVersionName, BuildConfig.VERSION_NAME))
        if (!isNewer) return "APK sürümü mevcut sürümden yeni değil"
        return null
    }

    private fun fetchLatestReleaseJson(): String {
        val request = Request.Builder()
            .url(GITHUB_LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", userAgent())
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw IOException("Güncelleme sunucusuna ulaşılamadı", e)
        }
        response.use {
            if (!it.isSuccessful) {
                if (it.code == 403 || it.code == 429) {
                    throw IOException("İstek sınırı aşıldı, biraz sonra tekrar dene")
                }
                throw IOException("Sunucu hatası (HTTP ${it.code})")
            }
            return it.body?.string() ?: throw IOException("Sunucudan boş yanıt geldi")
        }
    }

    private fun userAgent(): String = "AcikNamaz/${BuildConfig.VERSION_NAME} (Android)"
}
