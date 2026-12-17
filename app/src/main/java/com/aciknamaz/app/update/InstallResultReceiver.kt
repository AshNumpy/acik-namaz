package com.aciknamaz.app.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ApkInstaller.ACTION_INSTALL_RESULT) return
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = intent.parcelableIntentExtra(Intent.EXTRA_INTENT)
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirm) }
                        .onFailure { UpdateEvents.emit("Kurulum ekranı açılamadı") }
                } else {
                    UpdateEvents.emit("Kurulum ekranı açılamadı")
                }
            }
            PackageInstaller.STATUS_SUCCESS -> UpdateEvents.emit("Güncelleme kuruldu")
            else -> {
                val raw = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                val message = if (raw.contains("UPDATE_INCOMPATIBLE", ignoreCase = true) ||
                    raw.contains("signatures do not match", ignoreCase = true)
                ) {
                    "İmza uyuşmuyor; güncelleme için uygulamayı kaldırıp yeniden kurman gerekir"
                } else {
                    raw.ifBlank { "bilinmeyen hata" }
                }
                UpdateEvents.emit("Kurulum başarısız: $message")
            }
        }
    }

    private fun Intent.parcelableIntentExtra(name: String): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(name, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableExtra(name)
        }
}
