package com.glasstune.app.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.session.BitmapLoader
import coil.Coil
import coil.request.ImageRequest
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture

/** BitmapLoader berbasis Coil agar artwork jaringan tampil di notifikasi media. */
class CoilBitmapLoader(private val context: Context) : BitmapLoader {
    private val imageLoader = Coil.imageLoader(context)

    override fun supportsMimeType(mimeType: String): Boolean = true

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
        Futures.immediateFuture(BitmapFactory.decodeByteArray(data, 0, data.size))

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        val request = ImageRequest.Builder(context)
            .data(uri)
            .allowHardware(false)
            .target(
                onSuccess = { future.set(it.toBitmap()) },
                onError = { future.setException(IllegalStateException("artwork load failed")) },
            )
            .build()
        imageLoader.enqueue(request)
        return future
    }
}