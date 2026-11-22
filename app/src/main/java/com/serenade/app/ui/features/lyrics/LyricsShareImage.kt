package com.serenade.app.ui.features.lyrics

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import com.serenade.app.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class LyricsShareFormat(val label: String, val height: Int) {
    STORY("Story 9:16", 1920), SQUARE("Kotak 1:1", 1080),
}

enum class LyricsShareFont(val label: String, val family: String?) {
    IOS("iOS", "sans-serif"),
    IOS_ROUNDED("iOS Rounded", "sans-serif-rounded"),
    SYSTEM("System", null),
    SERIF("Serif", "serif"),
    MONOSPACE("Mono", "monospace"),
}

enum class LyricsShareBackground(val label: String) {
    GLASS("Glass"), SOLID("Solid"), LIQUID_MIUIX("Liquid Glass Miuix"), GRADIENT("Gradient"), AURALIS_BLUR("Auralis Frost"),
}

data class LyricsShareOptions(
    val format: LyricsShareFormat = LyricsShareFormat.STORY,
    val font: LyricsShareFont = LyricsShareFont.IOS,
    val background: LyricsShareBackground = LyricsShareBackground.LIQUID_MIUIX,
)

object LyricsShareImage {
    suspend fun share(context: Context, bitmap: Bitmap, title: String, artist: String) {
        val uri = withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, "lyrics-share").apply { mkdirs() }
            val file = File(directory, "lyrics-${UUID.randomUUID()}.png")
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        withContext(Dispatchers.Main) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "$title — $artist")
                clipData = ClipData.newRawUri("Lirik lagu", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "Bagikan lirik").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    suspend fun render(
        context: Context,
        song: Song,
        lines: List<String>,
        accent: Int,
        options: LyricsShareOptions,
    ): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080
        val height = options.format.height
        val story = options.format == LyricsShareFormat.STORY
        val accentColor = accent or (0xFF shl 24)
        val dark = options.background != LyricsShareBackground.SOLID
        val ink = if (dark) Color.WHITE else Color.rgb(36, 28, 40)
        val muted = if (dark) Color.rgb(218, 208, 226) else Color.rgb(112, 94, 115)

        val thumbUrl = song.thumbnail.ifBlank {
            if (song.videoId.isNotBlank() && !song.videoId.startsWith("ne:") && song.localUri.isBlank()) {
                "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg"
            } else ""
        }
        val artwork = if (thumbUrl.isNotBlank()) {
            try {
                Coil.imageLoader(context).execute(
                    ImageRequest.Builder(context).data(thumbUrl).allowHardware(false).size(260).build(),
                ).drawable?.toBitmap()
            } catch (_: Exception) { null }
        } else null

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (options.background) {
            LyricsShareBackground.SOLID -> {
                canvas.drawColor(Color.rgb(248, 244, 247))
            }
            LyricsShareBackground.GRADIENT -> {
                paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                    ColorUtils.blendARGB(accentColor, Color.rgb(28, 20, 42), 0.16f),
                    ColorUtils.blendARGB(accentColor, Color.rgb(225, 126, 188), 0.35f), Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                paint.shader = null
            }
            LyricsShareBackground.GLASS, LyricsShareBackground.LIQUID_MIUIX -> {
                paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                    ColorUtils.blendARGB(accentColor, Color.rgb(24, 20, 40), 0.42f),
                    ColorUtils.blendARGB(accentColor, Color.rgb(110, 62, 116), 0.54f), Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                paint.shader = null
                paint.color = ColorUtils.setAlphaComponent(Color.WHITE, 24)
                canvas.drawCircle(width * 0.88f, height * 0.10f, width * 0.42f, paint)
                canvas.drawCircle(width * 0.04f, height * 0.88f, width * 0.38f, paint)
            }
            LyricsShareBackground.AURALIS_BLUR -> {
                val frostBg = artwork?.let { com.serenade.app.ui.components.StackBlur.prepareFrostBackground(it, 180, 1.3f, 16) }
                if (frostBg != null) {
                    val scale = maxOf(width.toFloat() / frostBg.width, height.toFloat() / frostBg.height)
                    val matrix = Matrix().apply {
                        setScale(scale, scale)
                        postTranslate((width - frostBg.width * scale) / 2f, (height - frostBg.height * scale) / 2f)
                    }
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        shader = BitmapShader(frostBg, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
                    }
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
                    frostBg.recycle()
                } else {
                    paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                        Color.rgb(44, 30, 48), Color.rgb(18, 14, 24), Shader.TileMode.CLAMP)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                    paint.shader = null
                }
                val frostScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, 0f, height.toFloat(),
                        intArrayOf(Color.argb(85, 0, 0, 0), Color.argb(110, 0, 0, 0), Color.argb(150, 0, 0, 0)),
                        floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), frostScrim)
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ColorUtils.setAlphaComponent(accentColor, 35)
                }
                canvas.drawCircle(width * 0.82f, height * 0.14f, width * 0.42f, glowPaint)
            }
        }

        val margin = if (story) 68f else 54f
        val top = if (story) 210f else 72f
        val bottom = if (story) height - 210f else height - 72f
        val card = RectF(margin, top, width - margin, bottom)
        val cardRadius = if (story) 48f else 38f
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = when (options.background) {
                LyricsShareBackground.SOLID -> Color.WHITE
                LyricsShareBackground.GLASS -> ColorUtils.setAlphaComponent(Color.WHITE, 44)
                LyricsShareBackground.LIQUID_MIUIX -> ColorUtils.setAlphaComponent(Color.WHITE, 56)
                LyricsShareBackground.GRADIENT -> ColorUtils.setAlphaComponent(Color.WHITE, 38)
                LyricsShareBackground.AURALIS_BLUR -> ColorUtils.setAlphaComponent(Color.rgb(16, 14, 20), 160)
            }
            setShadowLayer(30f, 0f, 14f, ColorUtils.setAlphaComponent(Color.BLACK, if (dark) 52 else 20))
        }
        canvas.drawRoundRect(card, cardRadius, cardRadius, cardPaint)
        if (options.background == LyricsShareBackground.AURALIS_BLUR) {
            val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = 2f
                this.color = Color.argb(46, 255, 255, 255)
            }
            canvas.drawRoundRect(card, cardRadius, cardRadius, cardBorder)
        }
        if (options.background == LyricsShareBackground.LIQUID_MIUIX || options.background == LyricsShareBackground.GLASS) {
            val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(card.left, card.top, card.right, card.top + card.height() * 0.35f,
                    ColorUtils.setAlphaComponent(Color.WHITE, if (options.background == LyricsShareBackground.LIQUID_MIUIX) 78 else 48),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(card, cardRadius, cardRadius, Path.Direction.CW) })
            canvas.drawRect(card, sheen)
            canvas.restore()
        }

        val family = options.font.family?.let { Typeface.create(it, Typeface.NORMAL) } ?: Typeface.DEFAULT
        val innerPad = if (story) 56f else 46f

        // ── Header kartu (Spotify-style): Cover art di kiri atas + Judul & Artis di sampingnya ──
        val thumbSize = if (story) 124f else 98f
        val thumbRadius = 20f
        val thumbBounds = RectF(card.left + innerPad, card.top + innerPad, card.left + innerPad + thumbSize, card.top + innerPad + thumbSize)

        if (artwork != null) {
            val scale = maxOf(thumbBounds.width() / artwork.width, thumbBounds.height() / artwork.height)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(
                    thumbBounds.left + (thumbBounds.width() - artwork.width * scale) / 2f,
                    thumbBounds.top + (thumbBounds.height() - artwork.height * scale) / 2f,
                )
            }
            val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(artwork, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
            }
            canvas.drawRoundRect(thumbBounds, thumbRadius, thumbRadius, artPaint)
        } else {
            val placeholder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (dark) ColorUtils.setAlphaComponent(Color.WHITE, 34) else ColorUtils.setAlphaComponent(Color.BLACK, 24)
            }
            canvas.drawRoundRect(thumbBounds, thumbRadius, thumbRadius, placeholder)
            val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                style = Paint.Style.STROKE
                strokeWidth = 3f
                strokeCap = Paint.Cap.ROUND
            }
            val cx = thumbBounds.centerX()
            val cy = thumbBounds.centerY()
            canvas.drawLine(cx - 10f, cy - 6f, cx - 10f, cy + 6f, wavePaint)
            canvas.drawLine(cx, cy - 14f, cx, cy + 14f, wavePaint)
            canvas.drawLine(cx + 10f, cy - 8f, cx + 10f, cy + 8f, wavePaint)
        }

        val textLeft = thumbBounds.right + 24f
        val textWidth = (card.right - innerPad - textLeft).coerceAtLeast(100f)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = ink
            textSize = if (story) 36f else 28f
            typeface = Typeface.create(family, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = muted
            textSize = if (story) 25f else 20f
            typeface = family
            textAlign = Paint.Align.LEFT
        }

        val titleY = thumbBounds.top + (if (story) 50f else 38f)
        val artistY = titleY + (if (story) 42f else 32f)
        canvas.drawText(ellipsize(song.title, titlePaint, textWidth), textLeft, titleY, titlePaint)
        canvas.drawText(ellipsize(song.artist, artistPaint, textWidth), textLeft, artistY, artistPaint)

        // ── Footer di dalam kartu: watermark branding Spotify-style ──
        val footerY = card.bottom - (if (story) 52f else 38f)
        val waveBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            strokeCap = Paint.Cap.ROUND
        }
        val footX = card.left + innerPad
        canvas.drawLine(footX, footerY - 5f, footX, footerY + 5f, waveBarPaint)
        canvas.drawLine(footX + 6f, footerY - 11f, footX + 6f, footerY + 11f, waveBarPaint)
        canvas.drawLine(footX + 12f, footerY - 7f, footX + 12f, footerY + 7f, waveBarPaint)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = muted
            textSize = if (story) 23f else 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.12f
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("SERENADE", footX + 22f, footerY + 6f, brandPaint)

        // ── Body lirik di dalam kartu: Rata kiri, ukuran adaptif & lebih besar ──
        val selectedText = lines.joinToString("\n").ifBlank { "Pilih lirik untuk dibagikan" }
        val count = lines.size.coerceAtLeast(1)

        val availableTop = thumbBounds.bottom + (if (story) 56f else 38f)
        val availableBottom = footerY - (if (story) 48f else 32f)
        val availableHeight = availableBottom - availableTop
        val lyricContentWidth = (card.width() - innerPad * 2f).toInt().coerceAtLeast(100)

        // Target ukuran font lebih besar dan berani seperti Spotify
        val initialSize = when {
            count <= 2 -> if (story) 84f else 64f
            count <= 4 -> if (story) 68f else 52f
            count <= 7 -> if (story) 54f else 42f
            count <= 10 -> if (story) 44f else 34f
            else -> if (story) 36f else 28f
        }
        val minSize = if (story) 24f else 18f
        val maxLines = if (story) 18 else 11
        val lineSpacingExtra = if (story) 16f else 10f

        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = ink
            typeface = Typeface.create(family, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
            if (options.background == LyricsShareBackground.AURALIS_BLUR) {
                setShadowLayer(5f, 0f, 2f, Color.argb(80, 0, 0, 0))
            }
        }

        var currentSize = initialSize
        var layout: StaticLayout
        while (true) {
            lyricPaint.textSize = currentSize
            layout = StaticLayout.Builder.obtain(selectedText, 0, selectedText.length, lyricPaint, lyricContentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setLineSpacing(lineSpacingExtra, 1.15f)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            if (layout.height <= availableHeight || currentSize <= minSize) {
                break
            }
            currentSize -= 2f
        }

        val lyricTop = if (layout.height < availableHeight) {
            availableTop + (availableHeight - layout.height) / 2f
        } else {
            availableTop
        }

        canvas.save()
        canvas.translate(card.left + innerPad, lyricTop)
        layout.draw(canvas)
        canvas.restore()
        bitmap
    }

    private fun ellipsize(value: String, paint: TextPaint, width: Float): String =
        TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString()
}
