package com.serenade.app.data

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Segmentasi orang on-device (ML Kit Selfie Segmentation, model bundled).
 * Menghasilkan mask alpha seukuran foto: piksel orang = opaque, latar =
 * transparan. Dipakai efek depth Story: foto → kartu → orang di depan.
 *
 * Mengembalikan null bila tidak ada orang terdeteksi / gagal.
 */
object DepthSegmenter {

    suspend fun personMask(photo: Bitmap): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
            val client = Segmentation.getClient(options)
            try {
                val mask = Tasks.await(client.process(InputImage.fromBitmap(photo, 0)))
                val mw = mask.width
                val mh = mask.height
                val buf = mask.buffer
                val px = IntArray(mw * mh)
                var covered = 0
                for (i in px.indices) {
                    val conf = if (buf.hasRemaining()) buf.get() else 0f
                    // Kurva halus: <0.3 transparan, >0.7 opaque, linear di antaranya.
                    val t = (conf - 0.3f) / 0.4f
                    val clamped = if (t < 0f) 0f else if (t > 1f) 1f else t
                    val a = (clamped * 255f).toInt()
                    if (a > 128) covered++
                    px[i] = (a shl 24) or 0x00FFFFFF
                }
                if (covered < px.size * 0.005) return@withContext null
                val small = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
                small.setPixels(px, 0, mw, 0, 0, mw, mh)
                Bitmap.createScaledBitmap(small, photo.width, photo.height, true)
            } finally {
                client.close()
            }
        }.getOrNull()
    }
}
