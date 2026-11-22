package com.serenade.app.ui.features.poster

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import com.serenade.app.data.Song
import com.serenade.app.ui.features.recap.ShareCardStyle
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PosterDesign(val label: String) {
    PASTEL("Pastel"), MIDNIGHT("Malam"), EDITORIAL("Editorial"),
}

enum class PosterFormat(val label: String, val height: Int) {
    STORY("Story 9:16", 1920), SQUARE("Persegi 1:1", 1080),
}

data class PosterOptions(
    val design: PosterDesign = PosterDesign.PASTEL,
    val format: PosterFormat = PosterFormat.STORY,
    val message: String = "",
)

object SongPoster {
    suspend fun render(context: Context, song: Song, accent: Int, options: PosterOptions): Bitmap = withContext(Dispatchers.IO) {
        val height = options.format.height.toFloat()
        val story = options.format == PosterFormat.STORY
        val dark = options.design == PosterDesign.MIDNIGHT
        val editorial = options.design == PosterDesign.EDITORIAL
        val ink = if (dark) Color.rgb(255, 245, 252) else Color.rgb(40, 28, 38)
        val muted = if (dark) Color.rgb(202, 184, 203) else Color.rgb(115, 93, 106)
        val start = when (options.design) {
            PosterDesign.PASTEL -> Color.rgb(255, 244, 250)
            PosterDesign.MIDNIGHT -> Color.rgb(23, 18, 39)
            PosterDesign.EDITORIAL -> Color.rgb(246, 241, 229)
        }
        val end = when (options.design) {
            PosterDesign.PASTEL -> ColorUtils.blendARGB(Color.rgb(255, 218, 238), accent or (0xFF shl 24), 0.12f)
            PosterDesign.MIDNIGHT -> Color.rgb(70, 30, 77)
            PosterDesign.EDITORIAL -> Color.rgb(230, 221, 203)
        }
        val bitmap = Bitmap.createBitmap(1080, options.format.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 1080f, height, start, end, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, 1080f, height, paint)
        paint.shader = null
        paint.color = ColorUtils.setAlphaComponent(ink, if (editorial) 12 else 7)
        canvas.drawCircle(1030f, 90f, 400f, paint)
        canvas.drawCircle(0f, height - 80f, 420f, paint)
        val style = ShareCardStyle(accent)
        val coverSize = if (story) 816f else 560f
        val coverLeft = (1080f - coverSize) / 2f
        val coverTop = if (story) 230f else 110f
        val bounds = RectF(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize)
        val radius = if (editorial) 4f else 32f

        // Shadow kartu cover
        paint.color = ColorUtils.setAlphaComponent(ink, if (dark) 42 else 22)
        canvas.drawRoundRect(RectF(bounds.left - 10f, bounds.top + 12f, bounds.right + 10f, bounds.bottom + 26f), radius, radius, paint)

        val thumbUrl = song.thumbnail.ifBlank {
            if (song.videoId.isNotBlank() && !song.videoId.startsWith("ne:") && song.localUri.isBlank()) {
                "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg"
            } else ""
        }
        val artwork = style.artwork(context, thumbUrl, 800)
        paint.shader = null
        paint.color = if (dark) Color.rgb(45, 30, 52) else ColorUtils.blendARGB(start, end, 0.45f)
        canvas.drawRoundRect(bounds, radius, radius, paint)
        if (artwork != null) {
            style.cover(canvas, artwork, bounds, radius)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = 2f
                this.color = ColorUtils.setAlphaComponent(if (dark) Color.WHITE else Color.BLACK, if (dark) 35 else 22)
            }
            canvas.drawRoundRect(bounds, radius, radius, borderPaint)
        } else {
            style.cover(canvas, null, bounds, radius)
        }
        val titlePaint = style.text(if (story) 72f else 55f, ink, bold = true)
        if (editorial) titlePaint.typeface = Typeface.create("serif", Typeface.BOLD)
        drawTextBlock(canvas, song.title, 80f, if (story) 1192f else 718f, 920, titlePaint, 2)
        style.line(canvas, song.artist, 84f, if (story) 1410f else 920f, 912f, style.text(if (story) 36f else 30f, muted))
        if (options.message.isNotBlank()) {
            drawTextBlock(canvas, options.message.trim(), 84f, if (story) 1490f else 954f, 912,
                style.text(if (story) 38f else 26f, ink), if (story) 3 else 2)
        }
        if (story) {
            paint.color = ColorUtils.setAlphaComponent(ink, 45)
            paint.strokeWidth = 2f
            canvas.drawLine(84f, 1750f, 996f, 1750f, paint)
            paint.color = muted
            paint.textSize = 25f
            paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            val trackLength = if (song.durationSec > 0) " · ${song.durationSec / 60}:${(song.durationSec % 60).toString().padStart(2, '0')}" else ""
            canvas.drawText(song.artist.take(42) + trackLength, 84f, 1820f, paint)
        }
        bitmap
    }

    private fun drawTextBlock(canvas: Canvas, value: String, left: Float, top: Float, width: Int, paint: TextPaint, maxLines: Int) {
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }

    suspend fun save(context: Context, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Serenade-poster-${UUID.randomUUID()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Serenade")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
            val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            check(resolver.update(uri, ready, null, null) > 0)
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    suspend fun share(context: Context, bitmap: Bitmap, song: Song) {
        val uri = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "recap").apply { mkdirs() }
            val file = File(dir, "poster-${UUID.randomUUID()}.png")
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        withContext(Dispatchers.Main) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artist}")
                clipData = ClipData.newRawUri("Poster lagu", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "Bagikan poster").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
