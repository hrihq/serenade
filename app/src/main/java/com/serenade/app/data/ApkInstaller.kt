package com.serenade.app.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Pembaruan dalam app: unduh APK rilis lalu buka pemasang paket Android.
 *
 * Tanda tangan semua build sama (keystore tetap), jadi paket baru langsung
 * menimpa yang lama tanpa uninstall. Android tetap meminta izin
 * "pasang aplikasi tidak dikenal" sekali per sumber.
 */
object ApkInstaller {

    /**
     * Daftarkan unduhan APK ke DownloadManager. Notifikasi sistemnya sendiri
     * yang menawarkan pemasangan setelah selesai — dipakai dari notifikasi
     * pembaruan (tanpa membuka aktivitas dari latar belakang).
     */
    fun enqueue(context: Context, url: String): Long {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val name = "serenade-${System.currentTimeMillis()}.apk"
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Serenade")
            .setDescription("Mengunduh pembaruan...")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        return dm.enqueue(request)
    }

    /**
     * @param onProgress persen 0..100 (dipanggil saat berubah).
     * @return pesan error untuk ditampilkan, atau null bila pemasang terbuka.
     */
    suspend fun downloadAndInstall(
        context: Context,
        url: String,
        onProgress: (Int) -> Unit = {},
    ): String? = withContext(Dispatchers.IO) {
        var result: String? = null
        try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val id = enqueue(context, url)

            var lastPct = -1
            var finished = false
            while (!finished) {
                delay(700)
                val query = DownloadManager.Query().setFilterById(id)
                dm.query(query).use { c ->
                    if (c != null && c.moveToFirst()) {
                        val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                        when (status) {
                            DownloadManager.STATUS_SUCCESSFUL -> {
                                val uri = dm.getUriForDownloadedFile(id)
                                if (uri == null) {
                                    result = "Berkas unduhan tidak ditemukan."
                                } else {
                                    withContext(Dispatchers.Main) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW)
                                                    .setDataAndType(uri, "application/vnd.android.package-archive")
                                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }.onFailure { result = "Tidak bisa membuka pemasang paket." }
                                    }
                                }
                                finished = true
                            }
                            DownloadManager.STATUS_FAILED -> {
                                result = "Unduhan gagal. Coba lagi atau buka halaman release."
                                finished = true
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            result = "Gagal mengunduh: ${e.message?.take(70) ?: "error"}"
        }
        result
    }
}
