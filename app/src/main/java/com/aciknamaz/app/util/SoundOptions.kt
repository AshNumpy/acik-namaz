package com.aciknamaz.app.util

import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaScannerConnection
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlin.coroutines.resume

data class SoundOption(val uri: String?, val title: String)

fun loadSoundOptions(context: Context): List<SoundOption> {
    val options = mutableListOf(
        SoundOption(null, "Sistem varsayılanı"),
        SoundOption("silent", "Sessiz"),
    )
    val seen = mutableSetOf<String>()
    val types = listOf(
        RingtoneManager.TYPE_NOTIFICATION,
        RingtoneManager.TYPE_ALARM,
        RingtoneManager.TYPE_RINGTONE,
    )
    for (type in types) {
        val manager = RingtoneManager(context)
        manager.setType(type)
        val cursor = manager.cursor
        try {
            while (cursor.moveToNext()) {
                val uri = manager.getRingtoneUri(cursor.position)?.toString() ?: continue
                if (!seen.add(uri)) continue
                val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)?.takeIf { it.isNotBlank() } ?: "Ses"
                options += SoundOption(uri, title)
            }
        } finally {
            cursor.close()
        }
    }
    return options
}

private val labelCache = java.util.concurrent.ConcurrentHashMap<String, String>()

fun soundLabel(context: Context, soundUri: String?, soundName: String? = null): String = when (soundUri) {
    null -> "Sistem varsayılanı"
    "silent" -> "Sessiz"
    else -> soundName?.takeIf { it.isNotBlank() } ?: labelCache.getOrPut(soundUri) {
        runCatching {
            RingtoneManager.getRingtone(context, Uri.parse(soundUri))?.getTitle(context)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Özel ses"
    }
}

fun playPreview(context: Context, soundUri: String?, alarm: Boolean = false): Ringtone? {
    if (soundUri == "silent") return null
    val uri = soundUri?.let { Uri.parse(it) }
        ?: if (alarm) Settings.System.DEFAULT_ALARM_ALERT_URI else Settings.System.DEFAULT_NOTIFICATION_URI
    val ringtone = runCatching { RingtoneManager.getRingtone(context, uri) }.getOrNull() ?: return null
    if (alarm) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        runCatching { ringtone.audioAttributes = attrs }
    }
    runCatching { ringtone.play() }
    return ringtone
}

object CustomSoundStore {
    private const val FILE_PREFIX = "acik_namaz_sound_"
    private const val TITLE_PREFIX = "Açık Namaz - "
    private const val MAX_BYTES = 10L * 1024 * 1024
    private val KNOWN_EXTENSIONS = setOf("mp3", "ogg", "oga", "opus", "wav", "m4a", "aac", "flac", "amr", "3gp", "mid", "midi")

    data class ImportedSound(val uri: String, val name: String)

    suspend fun importSound(context: Context, source: Uri): Result<ImportedSound> = runCatching {
        val info = queryFileInfo(context, source)
        val displayName = info.first?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Özel ses"
        val mime = context.contentResolver.getType(source) ?: "audio/*"
        val extension = extensionFor(info.first, mime)
        val size = info.second
        if (size != null && size > MAX_BYTES) {
            throw IllegalArgumentException("Ses dosyası çok büyük (en fazla 10 MB)")
        }
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            importToMediaStore(context, source, mime, extension, displayName)
        } else {
            importLegacy(context, source, mime, extension)
        }
        ImportedSound(uri, displayName)
    }

    suspend fun deleteIfOwned(context: Context, soundUri: String?) {
        if (soundUri.isNullOrBlank() || soundUri == "silent") return
        if (!soundUri.startsWith("content://media/")) return
        runCatching {
            val resolver = context.contentResolver
            val uri = Uri.parse(soundUri)
            var owned = false
            var dataPath: String? = null
            val projection = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA)
            } else {
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
            }
            resolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    owned = cursor.getString(0)?.startsWith(FILE_PREFIX) == true
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        dataPath = cursor.getString(1)
                    }
                }
            }
            if (owned) {
                val deleted = resolver.delete(uri, null, null)
                if (deleted == 0 && dataPath != null) {
                    File(dataPath!!).delete()
                }
            }
        }
    }

    private fun queryFileInfo(context: Context, uri: Uri): Pair<String?, Long?> {
        var name: String? = null
        var size: Long? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                }
            }
        }
        return name to size
    }

    private fun extensionFor(name: String?, mime: String?): String {
        val fromName = name?.substringAfterLast('.', "")?.lowercase()?.takeIf { it in KNOWN_EXTENSIONS }
        if (fromName != null) return fromName
        return when {
            mime == null -> "mp3"
            mime.contains("mpeg") -> "mp3"
            mime.contains("ogg") -> "ogg"
            mime.contains("opus") -> "opus"
            mime.contains("wav") -> "wav"
            mime.contains("mp4") || mime.contains("m4a") -> "m4a"
            mime.contains("aac") -> "aac"
            mime.contains("flac") -> "flac"
            mime.contains("amr") -> "amr"
            mime.contains("midi") -> "mid"
            else -> "mp3"
        }
    }

    private fun importToMediaStore(
        context: Context,
        source: Uri,
        mime: String,
        extension: String,
        displayName: String,
    ): String {
        val resolver = context.contentResolver
        val fileName = "$FILE_PREFIX${System.currentTimeMillis()}.$extension"
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.MIME_TYPE, mime)
            put(MediaStore.Audio.Media.TITLE, "$TITLE_PREFIX$displayName")
            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_NOTIFICATIONS)
            put(MediaStore.Audio.Media.IS_NOTIFICATION, 1)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IllegalStateException("Ses dosyası oluşturulamadı")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                resolver.openInputStream(source)?.use { input ->
                    copyWithLimit(input, output)
                } ?: throw IllegalStateException("Ses dosyası açılamadı")
            } ?: throw IllegalStateException("Ses dosyası yazılamadı")
            val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri.toString()
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    private suspend fun importLegacy(
        context: Context,
        source: Uri,
        mime: String,
        extension: String,
    ): String {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_NOTIFICATIONS), "").apply { mkdirs() }
        val file = File(dir, "$FILE_PREFIX${System.currentTimeMillis()}.$extension")
        try {
            context.contentResolver.openInputStream(source)?.use { input ->
                file.outputStream().use { output -> copyWithLimit(input, output) }
            } ?: throw IllegalStateException("Ses dosyası açılamadı")
            val uri = scanFile(context, file.absolutePath, if (mime == "audio/*") null else mime)
                ?: throw IllegalStateException("Ses dosyası kütüphaneye eklenemedi")
            return uri.toString()
        } catch (t: Throwable) {
            runCatching { file.delete() }
            throw t
        }
    }

    private fun copyWithLimit(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_BYTES) throw IllegalArgumentException("Ses dosyası çok büyük (en fazla 10 MB)")
            output.write(buffer, 0, read)
        }
        if (total == 0L) throw IllegalArgumentException("Ses dosyası boş")
    }

    private suspend fun scanFile(context: Context, path: String, mime: String?): Uri? =
        suspendCancellableCoroutine { continuation ->
            MediaScannerConnection.scanFile(context, arrayOf(path), mime?.let { arrayOf(it) }) { _, uri ->
                if (continuation.isActive) continuation.resume(uri)
            }
        }
}
