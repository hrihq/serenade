package com.serenade.app.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Aksi "Unduh" dari notifikasi pembaruan. Hanya MENDAFTARKAN unduhan ke
 * DownloadManager — notifikasi sistemnya sendiri yang menawarkan pemasangan,
 * jadi tidak perlu membuka aktivitas dari latar belakang.
 */
class OtaInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val url = intent.getStringExtra(OtaNotifier.EXTRA_URL) ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ApkInstaller.enqueue(context, url)
                OtaNotifier.clear(context)
            } finally {
                pending.finish()
            }
        }
    }
}
