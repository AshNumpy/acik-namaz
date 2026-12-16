package com.aciknamaz.app.util

import android.content.Context
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings

data class SoundOption(val uri: String?, val title: String)

fun loadSoundOptions(context: Context): List<SoundOption> {
    val options = mutableListOf(
        SoundOption(null, "Sistem varsayılanı"),
        SoundOption("silent", "Sessiz"),
    )
    val seen = mutableSetOf<String>()
    for (type in listOf(RingtoneManager.TYPE_NOTIFICATION, RingtoneManager.TYPE_RINGTONE)) {
        val manager = RingtoneManager(context)
        manager.setType(type)
        val cursor = manager.cursor
        try {
            while (cursor.moveToNext()) {
                val uri = manager.getRingtoneUri(cursor.position)?.toString() ?: continue
                if (!seen.add(uri)) continue
                val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)?.takeIf { it.isNotBlank() } ?: "Bildirim sesi"
                options += SoundOption(uri, title)
            }
        } finally {
            cursor.close()
        }
    }
    return options
}

private val labelCache = java.util.concurrent.ConcurrentHashMap<String, String>()

fun soundLabel(context: Context, soundUri: String?): String = when (soundUri) {
    null -> "Sistem varsayılanı"
    "silent" -> "Sessiz"
    else -> labelCache.getOrPut(soundUri) {
        runCatching {
            RingtoneManager.getRingtone(context, Uri.parse(soundUri))?.getTitle(context)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Özel ses"
    }
}

fun playPreview(context: Context, soundUri: String?): Ringtone? {
    if (soundUri == "silent") return null
    val uri = soundUri?.let { Uri.parse(it) } ?: Settings.System.DEFAULT_NOTIFICATION_URI
    val ringtone = runCatching { RingtoneManager.getRingtone(context, uri) }.getOrNull() ?: return null
    runCatching { ringtone.play() }
    return ringtone
}
