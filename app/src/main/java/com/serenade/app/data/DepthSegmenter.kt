package com.serenade.app.data

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Segmentasi orang on-device (ML Kit Selfie Segmentation, model bundled).
 * Menghasilkan mask alpha seukuran foto: piksel orang = opaque, latar =
 * transparan. Dipakai efek depth Story: foto → kartu → orang di depan.
 *
 * PENTING: getBuffer() = ByteBuffer berisi float confidence (nativeOrder),
 * baca via getFloat() — BUKAN FloatBuffer.
 *
 * Hasil eksplisit (Ok / NoPerson / Error) supaya UI bisa menampilkan
 * penyebab sebenarnya, bukan sekadar "tidak terdeteksi".
 */
object DepthSegmenter {

    sealed class Result {
        data class Ok(val mask: Bitmap) : Result()
        data class NoPerson(val coveragePct: Float) : Result()
        data class Error(val message: String) : Result()
    }

    suspend fun personMask(photo: Bitmap): Result = withContext(Dispatchers.IO) {
        try {
            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
            val client = Segmentation.getClient(options)
            try {
                val mask = Tasks.await(client.process(InputImage.fromBitmap(photo, 0)), 30, TimeUnit.SECONDS)
                val mw = mask.width
                val mh = mask.height
                val buf: java.nio.ByteBuffer = mask.buffer
                buf.order(java.nio.ByteOrder.nativeOrder())
                val px = IntArray(mw * mh)
                var covered = 0
                for (i in px.indices) {
                    val conf: Float = if (buf.remaining() >= 4) buf.float else 0f
                    // Kurva halus: <0.3 transparan, >0.7 opaque, linear di antaranya.
                    val t: Float = (conf - 0.3f) / 0.4f
                    val clamped: Float = if (t < 0f) 0f else if (t > 1f) 1f else t
                    val a = (clamped * 255f).toInt()
                    if (a > 128) covered++
                    px[i] = (a shl 24) or 0x00FFFFFF
                }
                val pct = covered * 100f / px.size
                if (covered < px.size * 0.003) {
                    return@withContext Result.NoPerson(pct)
                }
                val small = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
                small.setPixels(px, 0, mw, 0, 0, mw, mh)
                val scaled = if (mw == photo.width && mh == photo.height) small
                else Bitmap.createScaledBitmap(small, photo.width, photo.height, true)
                Result.Ok(scaled)
            } finally {
                client.close()
            }
        } catch (e: Exception) {
            Result.Error(e.message ?: e.javaClass.simpleName)
        }
    }
}
