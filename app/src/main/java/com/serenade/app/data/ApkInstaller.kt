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

    private const val PREF = "ota_download"
    private const val KEY_ID = "id"
    private const val KEY_URL = "url"

    /**
     * Daftarkan unduhan APK ke DownloadManager. ID + URL disimpan supaya
     * membuka ulang aplikasi (atau menekan Unduh lagi) tidak mengantri ulang
     * unduhan yang masih berjalan — DownloadManager tetap melanjutkannya
     * walau aplikasi dihapus dari recent apps.
     */
    fun enqueue(context: Context, url: String): Long {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val oldId = prefs.getLong(KEY_ID, -1L)
        if (oldId != -1L && prefs.getString(KEY_URL, "") == url) {
            val cursor = dm.query(DownloadManager.Query().setFilterById(oldId))
            if (cursor != null) {
                val reusable = cursor.use { c ->
                    c.moveToFirst() && when (c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                        DownloadManager.STATUS_PENDING,
                        DownloadManager.STATUS_RUNNING,
                        DownloadManager.STATUS_SUCCESSFUL, -> true
                        else -> false
                    }
                }
                if (reusable) return oldId
            }
        }
        val name = "serenade-${System.currentTimeMillis()}.apk"
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Serenade")
            .setDescription("Mengunduh pembaruan...")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        val id = dm.enqueue(request)
        prefs.edit().putLong(KEY_ID, id).putString(KEY_URL, url).apply()
        return id
    }

    /** Hapus catatan unduhan setelah selesai/gagal. */
    fun clear(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().remove(KEY_ID).remove(KEY_URL).apply()
    }

    /** Persentase unduhan tersimpan (0..1) untuk dipulihkan saat buka ulang. */
    fun savedProgress(context: Context): Float {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong(KEY_ID, -1L)
        if (id == -1L) return 0f
        val cursor = dm.query(DownloadManager.Query().setFilterById(id)) ?: return 0f
        return cursor.use { c ->
            if (!c.moveToFirst()) 0f else {
                val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
            }
        }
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
                    if (c == null || !c.moveToFirst()) {
                        result = "Unduhan tidak ditemukan. Coba lagi."
                        finished = true
                    } else {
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
                                clear(context)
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
                                clear(context)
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
