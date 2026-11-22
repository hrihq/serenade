package com.serenade.app.ui.features.poster

import android.content.ClipData
import android.content.ContentValues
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
import android.os.Environment
import android.provider.MediaStore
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
import com.serenade.app.ui.features.recap.ShareCardStyle
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PosterDesign(val label: String) {
    AESTHETIC("Aesthetic Light"),
    MIDNIGHT("Midnight Dark"),
    VINYL("Vinyl Disc"),
    EDITORIAL("Editorial"),
    DEPTH("Depth Lockscreen"),
    AURALIS_FROST("Auralis Frost"),
}

enum class PosterFormat(val label: String, val width: Int, val height: Int, val ratio: Float) {
    SQUARE("1:1 Kotak", 1080, 1080, 1f),
    PORTRAIT("3:4 Potret", 1080, 1440, 3f / 4f),
    STORY("9:16 Story", 1080, 1920, 9f / 16f),
}

enum class ExportFormat(val label: String, val ext: String, val mime: String) {
    PNG("PNG", "png", "image/png"),
    JPEG("JPEG", "jpg", "image/jpeg"),
}

data class PosterOptions(
    val design: PosterDesign = PosterDesign.AESTHETIC,
    val format: PosterFormat = PosterFormat.PORTRAIT,
    val exportFormat: ExportFormat = ExportFormat.PNG,
    val message: String = "",
    val customPhotoUri: String? = null,
)

object SongPoster {
    suspend fun render(context: Context, song: Song, accent: Int, options: PosterOptions): Bitmap = withContext(Dispatchers.IO) {
        val width = options.format.width.toFloat()
        val height = options.format.height.toFloat()
        val accentColor = accent or (0xFF shl 24)
        val style = ShareCardStyle(accent)

        val thumbUrl = song.thumbnail.ifBlank {
            if (song.videoId.isNotBlank() && !song.videoId.startsWith("ne:") && song.localUri.isBlank()) {
                "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg"
            } else ""
        }
        val artwork = style.artwork(context, thumbUrl, 900)
        val customBitmap = options.customPhotoUri?.let { uriStr ->
            loadScaledBitmap(context, uriStr, 1920)
        }
        val effectiveArtwork = if (options.design != PosterDesign.DEPTH && customBitmap != null) customBitmap else artwork

        val bitmap = Bitmap.createBitmap(options.format.width, options.format.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // ── 1. Latar Belakang Poster ──
        val isAesthetic = options.design == PosterDesign.AESTHETIC
        val isDark = options.design == PosterDesign.MIDNIGHT || options.design == PosterDesign.VINYL || options.design == PosterDesign.DEPTH

        if (options.design == PosterDesign.DEPTH) {
            renderDepthLockscreen(canvas, song, artwork, customBitmap, options, width, height, accentColor, style)
        } else if (options.design == PosterDesign.AURALIS_FROST) {
            renderAuralisFrost(canvas, song, effectiveArtwork, options, width, height, accentColor, style)
        } else {
            val bgStart = when (options.design) {
                PosterDesign.AESTHETIC -> Color.rgb(247, 244, 239)
                PosterDesign.MIDNIGHT -> Color.rgb(18, 14, 26)
                PosterDesign.VINYL -> Color.rgb(15, 13, 20)
                PosterDesign.EDITORIAL -> Color.rgb(246, 241, 232)
                else -> Color.rgb(24, 20, 32)
            }
            val bgEnd = when (options.design) {
                PosterDesign.AESTHETIC -> Color.rgb(238, 233, 226)
                PosterDesign.MIDNIGHT -> Color.rgb(46, 22, 52)
                PosterDesign.VINYL -> Color.rgb(28, 22, 36)
                PosterDesign.EDITORIAL -> Color.rgb(230, 222, 210)
                else -> Color.rgb(16, 14, 22)
            }
            paint.shader = LinearGradient(0f, 0f, width, height, bgStart, bgEnd, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width, height, paint)
            paint.shader = null

            // Pendar lembut warna aksen di latar belakang
            paint.color = ColorUtils.setAlphaComponent(accentColor, if (isDark) 35 else 22)
            canvas.drawCircle(width * 0.84f, height * 0.15f, width * 0.44f, paint)

            if (options.design == PosterDesign.EDITORIAL) {
                renderEditorialCard(canvas, song, effectiveArtwork, options, width, height, style)
            } else {
                renderFloatingPlayerCard(canvas, song, effectiveArtwork, options, width, height, accentColor, isAesthetic, isDark, style)
            }
        }

        if (options.design != PosterDesign.DEPTH && options.design != PosterDesign.AURALIS_FROST) {
            // ── 2. Watermark Branding Kapsul Serenade ──
            val pillWidth = 224f
            val pillHeight = 52f
            val pillLeft = (width - pillWidth) / 2f
            val pillTop = height - (if (options.format == PosterFormat.STORY) 72f else 54f)
            val pillRect = RectF(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight)

            val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (isDark) Color.argb(175, 24, 20, 34) else Color.argb(190, 255, 255, 255)
            }
            canvas.drawRoundRect(pillRect, 26f, 26f, pillBg)

            val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = 1.5f
                this.color = if (isDark) Color.argb(55, 255, 255, 255) else Color.argb(32, 0, 0, 0)
            }
            canvas.drawRoundRect(pillRect, 26f, 26f, pillBorder)

            val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (isDark) Color.WHITE else Color.rgb(64, 56, 51)
                this.textSize = 21f
                this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                this.textAlign = Paint.Align.CENTER
            }
            canvas.drawText("♫ Serenade", pillRect.centerX(), pillRect.centerY() + 7f, brandPaint)
        }

        bitmap
    }

    private fun renderFloatingPlayerCard(
        canvas: Canvas,
        song: Song,
        artwork: Bitmap?,
        options: PosterOptions,
        width: Float,
        height: Float,
        accentColor: Int,
        isAesthetic: Boolean,
        isDark: Boolean,
        style: ShareCardStyle,
    ) {
        val cardMargin = when (options.format) {
            PosterFormat.SQUARE -> 64f
            PosterFormat.PORTRAIT -> 82f
            PosterFormat.STORY -> 96f
        }
        val cardWidth = width - cardMargin * 2f

        val (cardTop, cardHeight) = when (options.format) {
            PosterFormat.STORY -> 220f to 1360f
            PosterFormat.PORTRAIT -> 120f to 1130f
            PosterFormat.SQUARE -> 72f to 870f
        }
        val cardRect = RectF(cardMargin, cardTop, cardMargin + cardWidth, cardTop + cardHeight)
        val cardRadius = 38f

        // Multi-layer bayangan lembut (soft realistic drop shadow)
        val shadowAlpha1 = if (isDark) 60 else 16
        val shadowAlpha2 = if (isDark) 90 else 26
        val shadowAlpha3 = if (isDark) 50 else 20
        canvas.drawRoundRect(RectF(cardRect.left - 10f, cardRect.top + 20f, cardRect.right + 10f, cardRect.bottom + 32f), cardRadius, cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(shadowAlpha1, 0, 0, 0) })
        canvas.drawRoundRect(RectF(cardRect.left - 6f, cardRect.top + 10f, cardRect.right + 6f, cardRect.bottom + 20f), cardRadius, cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(shadowAlpha2, 0, 0, 0) })
        canvas.drawRoundRect(RectF(cardRect.left - 2f, cardRect.top + 4f, cardRect.right + 2f, cardRect.bottom + 10f), cardRadius, cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(shadowAlpha3, 0, 0, 0) })

        // Badan kartu
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (isAesthetic) Color.WHITE else if (options.design == PosterDesign.MIDNIGHT) Color.argb(225, 24, 19, 34) else Color.argb(235, 22, 18, 30)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardPaint)

        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 1.5f
            this.color = if (isDark) Color.argb(55, 255, 255, 255) else Color.argb(22, 0, 0, 0)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBorder)

        val pad = if (options.format == PosterFormat.SQUARE) 34f else 46f
        val innerWidth = cardWidth - pad * 2f

        // Artwork atau Vinyl Disc
        val artTop = cardRect.top + pad
        val artSize = if (options.format == PosterFormat.SQUARE) 460f else if (options.format == PosterFormat.PORTRAIT) 620f else innerWidth
        val artRect = RectF(cardRect.left + pad, artTop, cardRect.left + pad + innerWidth, artTop + artSize)

        if (options.design == PosterDesign.VINYL) {
            val discRadius = artSize * 0.46f
            val cx = artRect.centerX()
            val cy = artRect.centerY()

            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = 4f
                this.color = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.45f)
            }
            canvas.drawCircle(cx, cy, discRadius + 8f, glowPaint)

            val vinylPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 16, 22) }
            canvas.drawCircle(cx, cy, discRadius, vinylPaint)

            val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = 1.5f
                this.color = Color.argb(32, 255, 255, 255)
            }
            for (step in 1..5) {
                canvas.drawCircle(cx, cy, discRadius * (0.45f + step * 0.09f), groovePaint)
            }

            val centerRadius = discRadius * 0.42f
            val centerBounds = RectF(cx - centerRadius, cy - centerRadius, cx + centerRadius, cy + centerRadius)
            style.cover(canvas, artwork, centerBounds, centerRadius)

            val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(26, 20, 36) }
            canvas.drawCircle(cx, cy, 14f, holePaint)
        } else {
            style.cover(canvas, artwork, artRect, 28f)
            val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = 1.5f
                this.color = if (isDark) Color.argb(45, 255, 255, 255) else Color.argb(22, 0, 0, 0)
            }
            canvas.drawRoundRect(artRect, 28f, 28f, artBorder)
        }

        // Judul Lagu & Artis
        val textTop = artRect.bottom + (if (options.format == PosterFormat.SQUARE) 24f else 38f)
        val textColor = if (isDark) Color.WHITE else Color.rgb(26, 23, 22)
        val textMuted = if (isDark) Color.rgb(195, 185, 205) else Color.rgb(118, 110, 105)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = textColor
            this.textSize = if (options.format == PosterFormat.SQUARE) 34f else 42f
            this.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            this.textAlign = Paint.Align.LEFT
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = textMuted
            this.textSize = if (options.format == PosterFormat.SQUARE) 22f else 26f
            this.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            this.textAlign = Paint.Align.LEFT
        }

        val maxTextWidth = innerWidth - 64f
        canvas.drawText(TextUtils.ellipsize(song.title, titlePaint, maxTextWidth, TextUtils.TruncateAt.END).toString(), cardRect.left + pad, textTop, titlePaint)
        canvas.drawText(TextUtils.ellipsize(song.artist, artistPaint, maxTextWidth, TextUtils.TruncateAt.END).toString(), cardRect.left + pad, textTop + (if (options.format == PosterFormat.SQUARE) 36f else 44f), artistPaint)

        // Ikon hati di kanan sejajar judul
        val heartPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (isDark) ColorUtils.blendARGB(accentColor, Color.WHITE, 0.6f) else Color.rgb(168, 160, 153)
            this.textSize = if (options.format == PosterFormat.SQUARE) 34f else 38f
            this.textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("♡", cardRect.right - pad, textTop - 2f, heartPaint)

        // Bilah Timeline / Seekbar
        val seekY = textTop + (if (options.format == PosterFormat.SQUARE) 74f else 98f)
        val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (isDark) Color.argb(48, 255, 255, 255) else Color.rgb(232, 228, 223)
            this.strokeWidth = 5f
            this.strokeCap = Paint.Cap.ROUND
        }
        val barPlayed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (isDark) ColorUtils.blendARGB(accentColor, Color.WHITE, 0.45f) else Color.rgb(32, 28, 26)
            this.strokeWidth = 5f
            this.strokeCap = Paint.Cap.ROUND
        }
        val playedProgress = innerWidth * 0.38f
        canvas.drawLine(cardRect.left + pad, seekY, cardRect.right - pad, seekY, barTrack)
        canvas.drawLine(cardRect.left + pad, seekY, cardRect.left + pad + playedProgress, seekY, barPlayed)

        // Lingkaran thumb scrubber
        val thumbCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (isDark) Color.WHITE else Color.rgb(32, 28, 26)
        }
        canvas.drawCircle(cardRect.left + pad + playedProgress, seekY, 7f, thumbCircle)

        // Waktu lagu: kiri 0:24, kanan sisa durasi
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = textMuted
            this.textSize = 20f
        }
        val timeY = seekY + 28f
        canvas.drawText("0:24", cardRect.left + pad, timeY, timePaint)
        val remTime = if (song.durationSec > 24) {
            val rem = song.durationSec - 24
            "-${rem / 60}:${(rem % 60).toString().padStart(2, '0')}"
        } else "-3:12"
        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(remTime, cardRect.right - pad, timeY, timePaint)

        // Tombol kontrol pemutar musik (5 tombol rata seimbang)
        val ctrlY = timeY + (if (options.format == PosterFormat.SQUARE) 56f else 78f)
        val btnSecondary = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (isDark) Color.argb(175, 255, 255, 255) else Color.rgb(138, 130, 123)
            this.textSize = if (options.format == PosterFormat.SQUARE) 28f else 34f
            this.textAlign = Paint.Align.CENTER
        }
        val btnPrimary = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = textColor
            this.textSize = if (options.format == PosterFormat.SQUARE) 34f else 42f
            this.textAlign = Paint.Align.CENTER
        }

        val step = innerWidth / 4f
        val x0 = cardRect.left + pad
        canvas.drawText("⇄", x0, ctrlY, btnSecondary)
        canvas.drawText("⏮", x0 + step, ctrlY, btnPrimary)
        val playPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = textColor
            this.textSize = if (options.format == PosterFormat.SQUARE) 38f else 46f
            this.textAlign = Paint.Align.CENTER
        }
        canvas.drawText("▶", x0 + step * 2f, ctrlY + 2f, playPaint)
        canvas.drawText("⏭", x0 + step * 3f, ctrlY, btnPrimary)
        canvas.drawText("🔁", x0 + step * 4f, ctrlY, btnSecondary)

        // Pesan pribadi opsional
        if (options.message.isNotBlank() && options.format != PosterFormat.SQUARE) {
            val msgTop = ctrlY + 54f
            val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = textColor
                this.textSize = 23f
                this.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            drawTextBlock(canvas, options.message.trim(), cardRect.left + pad, msgTop, innerWidth.toInt(), msgPaint, 2)
        }
    }

    private fun renderEditorialCard(
        canvas: Canvas,
        song: Song,
        artwork: Bitmap?,
        options: PosterOptions,
        width: Float,
        height: Float,
        style: ShareCardStyle,
    ) {
        val coverSize = if (options.format == PosterFormat.STORY) 800f else if (options.format == PosterFormat.PORTRAIT) 720f else 560f
        val coverLeft = (width - coverSize) / 2f
        val coverTop = if (options.format == PosterFormat.STORY) 230f else 110f
        val bounds = RectF(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize)

        style.cover(canvas, artwork, bounds, 32f)

        val ink = Color.rgb(38, 28, 36)
        val muted = Color.rgb(118, 96, 110)
        val titlePaint = style.text(if (options.format == PosterFormat.STORY) 64f else 50f, ink, bold = true)
        drawTextBlock(canvas, song.title, 88f, bounds.bottom + 42f, (width - 176f).toInt(), titlePaint, 2)
        style.line(canvas, song.artist, 90f, bounds.bottom + (if (options.format == PosterFormat.STORY) 136f else 112f), width - 180f, style.text(30f, muted))

        if (options.message.isNotBlank()) {
            drawTextBlock(canvas, options.message.trim(), 90f, bounds.bottom + 184f, (width - 180f).toInt(), style.text(26f, ink), 2)
        }
    }

    private fun renderAuralisFrost(
        canvas: Canvas,
        song: Song,
        artwork: Bitmap?,
        options: PosterOptions,
        width: Float,
        height: Float,
        accentColor: Int,
        style: ShareCardStyle,
    ) {
        val frostBg = artwork?.let { com.serenade.app.ui.components.StackBlur.prepareFrostBackground(it, 200, 1.3f, 16) }
        if (frostBg != null) {
            val scale = maxOf(width / frostBg.width, height / frostBg.height)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate((width - frostBg.width * scale) / 2f, (height - frostBg.height * scale) / 2f)
            }
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(frostBg, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
            }
            canvas.drawRect(0f, 0f, width, height, bgPaint)
            frostBg.recycle()
        } else {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, width, height, Color.rgb(32, 24, 38), Color.rgb(18, 14, 24), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, width, height, bgPaint)
        }

        val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height,
                intArrayOf(Color.argb(85, 0, 0, 0), Color.argb(105, 0, 0, 0), Color.argb(150, 0, 0, 0)),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, scrim)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(accentColor, 40)
        }
        canvas.drawCircle(width * 0.85f, height * 0.12f, width * 0.44f, glowPaint)

        val padH = when (options.format) {
            PosterFormat.SQUARE -> 54f
            PosterFormat.PORTRAIT -> 64f
            PosterFormat.STORY -> 72f
        }
        val padV = when (options.format) {
            PosterFormat.SQUARE -> 54f
            PosterFormat.PORTRAIT -> 72f
            PosterFormat.STORY -> 96f
        }
        val cardRect = RectF(padH, padV, width - padH, height - padV)
        val cardRadius = 36f

        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 20, 18, 26)
            setShadowLayer(28f, 0f, 12f, Color.argb(80, 0, 0, 0))
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBg)

        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 2f
            this.color = Color.argb(55, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBorder)

        val brandY = cardRect.top + 48f
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.12f
        }
        canvas.drawText("♫ SERENADE", cardRect.right - 36f, brandY, brandPaint)

        val artPad = 36f
        val artTop = brandY + 36f
        val innerWidth = cardRect.width() - artPad * 2f
        val artSize = when (options.format) {
            PosterFormat.SQUARE -> 440f
            PosterFormat.PORTRAIT -> 620f
            PosterFormat.STORY -> innerWidth
        }
        val artRect = RectF(cardRect.left + artPad, artTop, cardRect.left + artPad + innerWidth, artTop + artSize)
        style.cover(canvas, artwork, artRect, 26f)

        val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 1.5f
            this.color = Color.argb(50, 255, 255, 255)
        }
        canvas.drawRoundRect(artRect, 26f, 26f, artBorder)

        val textTop = artRect.bottom + 42f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (options.format == PosterFormat.SQUARE) 34f else 42f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setShadowLayer(6f, 0f, 2f, Color.argb(90, 0, 0, 0))
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 195, 215)
            textSize = if (options.format == PosterFormat.SQUARE) 22f else 26f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val textWidth = innerWidth - 50f
        canvas.drawText(TextUtils.ellipsize(song.title, titlePaint, textWidth, TextUtils.TruncateAt.END).toString(), cardRect.left + artPad, textTop, titlePaint)
        canvas.drawText(TextUtils.ellipsize(song.artist, artistPaint, textWidth, TextUtils.TruncateAt.END).toString(), cardRect.left + artPad, textTop + 42f, artistPaint)

        val seekY = textTop + 92f
        val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 255, 255, 255)
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        val barPlayed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.45f)
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        val progress = innerWidth * 0.42f
        canvas.drawLine(cardRect.left + artPad, seekY, cardRect.right - artPad, seekY, barTrack)
        canvas.drawLine(cardRect.left + artPad, seekY, cardRect.left + artPad + progress, seekY, barPlayed)
        canvas.drawCircle(cardRect.left + artPad + progress, seekY, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val timeY = seekY + 28f
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 170, 190)
            textSize = 20f
        }
        canvas.drawText("1:08", cardRect.left + artPad, timeY, timePaint)
        val rem = if (song.durationSec > 68) {
            val r = song.durationSec - 68
            "-${r / 60}:${(r % 60).toString().padStart(2, '0')}"
        } else "-2:30"
        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(rem, cardRect.right - artPad, timeY, timePaint)

        val ctrlY = timeY + (if (options.format == PosterFormat.SQUARE) 56f else 74f)
        val cx = cardRect.centerX()
        val playPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (options.format == PosterFormat.SQUARE) 38f else 46f
            textAlign = Paint.Align.CENTER
        }
        val secPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 195, 215)
            textSize = if (options.format == PosterFormat.SQUARE) 28f else 34f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("▶", cx, ctrlY + 2f, playPaint)
        canvas.drawText("⏮", cx - (if (options.format == PosterFormat.SQUARE) 120f else 160f), ctrlY, secPaint)
        canvas.drawText("⏭", cx + (if (options.format == PosterFormat.SQUARE) 120f else 160f), ctrlY, secPaint)

        if (options.message.isNotBlank() && options.format != PosterFormat.SQUARE) {
            val msgTop = ctrlY + 52f
            val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(220, 215, 230)
                textSize = 22f
                typeface = Typeface.create("sans-serif-italic", Typeface.NORMAL)
            }
            drawTextBlock(canvas, "“${options.message.trim()}”", cardRect.left + artPad, msgTop, innerWidth.toInt(), msgPaint, 2)
        }
    }

    private suspend fun loadScaledBitmap(context: Context, uriString: String, maxDim: Int): Bitmap? = try {
        Coil.imageLoader(context).execute(
            ImageRequest.Builder(context)
                .data(uriString)
                .allowHardware(false)
                .size(maxDim)
                .build()
        ).drawable?.toBitmap()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun renderDepthLockscreen(
        canvas: Canvas,
        song: Song,
        artwork: Bitmap?,
        customBitmap: Bitmap?,
        options: PosterOptions,
        width: Float,
        height: Float,
        accentColor: Int,
        style: ShareCardStyle,
    ) {
        val now = ZonedDateTime.now()
        val dateStr = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("id", "ID")))
            .replaceFirstChar { it.uppercase() }
        val timeStr = now.format(DateTimeFormatter.ofPattern("HH:mm"))

        val isStory = options.format == PosterFormat.STORY
        val isPortrait = options.format == PosterFormat.PORTRAIT

        // 1. Gambar latar belakang wallpaper
        val wallpaper = customBitmap ?: artwork
        if (wallpaper != null) {
            val scale = maxOf(width / wallpaper.width, height / wallpaper.height)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate((width - wallpaper.width * scale) / 2f, (height - wallpaper.height * scale) / 2f)
            }
            val wpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(wallpaper, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(matrix)
                }
            }
            canvas.drawRect(0f, 0f, width, height, wpPaint)

            if (customBitmap == null) {
                // Beri lapisan gelap elegan bila menggunakan artwork album sebagai wallpaper
                canvas.drawRect(0f, 0f, width, height, Paint().apply { color = Color.argb(150, 14, 12, 18) })
            }
        } else {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, width, height, Color.rgb(18, 16, 24), Color.rgb(38, 22, 45), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, width, height, bgPaint)
        }

        // Pendar aksen lembut
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(accentColor, 40)
        }
        canvas.drawCircle(width * 0.5f, height * 0.28f, width * 0.45f, glowPaint)

        // Scrim gelap di bagian atas dan bawah agar teks dan kartu kontras maksimal
        val topScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, height * 0.38f, Color.argb(130, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width, height * 0.38f, topScrim)

        val botScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, height * 0.5f, 0f, height, Color.TRANSPARENT, Color.argb(160, 0, 0, 0), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, height * 0.5f, width, height, botScrim)

        // 2. Lockscreen Clock (iOS / HyperOS Style)
        val lockY = if (isStory) 100f else if (isPortrait) 75f else 55f
        val dateY = if (isStory) 180f else if (isPortrait) 130f else 95f
        val clockY = if (isStory) 350f else if (isPortrait) 265f else 205f
        val clockSize = if (isStory) 175f else if (isPortrait) 138f else 105f

        val lockPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = if (isStory) 28f else 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("🔒", width / 2f, lockY, lockPaint)

        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            textSize = if (isStory) 30f else if (isPortrait) 26f else 22f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 3f, Color.argb(100, 0, 0, 0))
        }
        canvas.drawText(dateStr, width / 2f, dateY, datePaint)

        val clockPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = clockSize
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(16f, 0f, 4f, Color.argb(110, 0, 0, 0))
        }
        canvas.drawText(timeStr, width / 2f, clockY, clockPaint)

        // Depth effect: Bila custom photo memiliki transparansi (cutout/sticker), gambar kembali subject di depan jam
        if (customBitmap != null && customBitmap.hasAlpha()) {
            val scale = maxOf(width / customBitmap.width, height / customBitmap.height)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate((width - customBitmap.width * scale) / 2f, (height - customBitmap.height * scale) / 2f)
            }
            val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(customBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(matrix)
                }
            }
            canvas.drawRect(0f, 0f, width, height, fgPaint)
        }

        // 3. Floating Player Card (Frosted Glass iOS Style)
        val cardMargin = if (isStory) 48f else 40f
        val cardWidth = width - cardMargin * 2f
        val cardHeight = if (isStory) 440f else if (isPortrait) 380f else 320f
        val cardTop = if (isStory) 1240f else if (isPortrait) 820f else 620f
        val cardRect = RectF(cardMargin, cardTop, cardMargin + cardWidth, cardTop + cardHeight)
        val cardRadius = 40f

        // Drop shadow kartu pemutar musik
        canvas.drawRoundRect(RectF(cardRect.left - 6f, cardRect.top + 8f, cardRect.right + 6f, cardRect.bottom + 18f), cardRadius, cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) })

        // Latar frosted glass kartu
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 20, 20, 25)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBg)

        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(60, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBorder)

        // Thumbnail lagu di kiri kartu
        val pad = if (isStory) 34f else 28f
        val thumbSize = if (isStory) 170f else if (isPortrait) 150f else 125f
        val thumbRect = RectF(cardRect.left + pad, cardRect.top + pad, cardRect.left + pad + thumbSize, cardRect.top + pad + thumbSize)
        style.cover(canvas, artwork, thumbRect, 22f)

        val thumbBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 1f
            color = Color.argb(50, 255, 255, 255)
        }
        canvas.drawRoundRect(thumbRect, 22f, 22f, thumbBorder)

        // Judul Lagu & Artis di samping thumbnail
        val textLeft = thumbRect.right + 24f
        val textWidth = cardRect.right - pad - textLeft

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isStory) 36f else if (isPortrait) 30f else 26f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 180, 190)
            textSize = if (isStory) 24f else if (isPortrait) 22f else 19f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText(
            TextUtils.ellipsize(song.title, titlePaint, textWidth - 60f, TextUtils.TruncateAt.END).toString(),
            textLeft,
            thumbRect.top + (if (isStory) 46f else 38f),
            titlePaint,
        )
        canvas.drawText(
            TextUtils.ellipsize(song.artist, artistPaint, textWidth - 60f, TextUtils.TruncateAt.END).toString(),
            textLeft,
            thumbRect.top + (if (isStory) 88f else 74f),
            artistPaint,
        )

        // Badge output audio di kanan judul
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.6f)
            textSize = 22f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("((•))", cardRect.right - pad, thumbRect.top + 42f, badgePaint)

        // Pesan pribadi opsional bila ada
        if (options.message.isNotBlank() && isStory) {
            val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(215, 215, 225)
                textSize = 20f
                typeface = Typeface.create("sans-serif-italic", Typeface.NORMAL)
            }
            canvas.drawText(
                TextUtils.ellipsize("“${options.message.trim()}”", msgPaint, textWidth, TextUtils.TruncateAt.END).toString(),
                textLeft,
                thumbRect.top + 126f,
                msgPaint,
            )
        }

        // Seekbar / Progress
        val seekY = thumbRect.bottom + (if (isStory) 34f else 26f)
        val barLeft = cardRect.left + pad
        val barRight = cardRect.right - pad
        val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 255, 255, 255)
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        val barPlayed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.45f)
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        val playedProgress = (barRight - barLeft) * 0.42f
        canvas.drawLine(barLeft, seekY, barRight, seekY, barTrack)
        canvas.drawLine(barLeft, seekY, barLeft + playedProgress, seekY, barPlayed)
        canvas.drawCircle(barLeft + playedProgress, seekY, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        // Waktu lagu
        val timeY = seekY + 24f
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(160, 160, 170)
            textSize = 19f
        }
        canvas.drawText("1:24", barLeft, timeY, timePaint)
        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("-2:48", barRight, timeY, timePaint)

        // Tombol kontrol media
        val ctrlY = timeY + (if (isStory) 58f else 48f)
        val cx = cardRect.centerX()
        val playCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val playIcon = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (isStory) 30f else 26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val circleRadius = if (isStory) 28f else 24f
        canvas.drawCircle(cx, ctrlY - 8f, circleRadius, playCircle)
        canvas.drawText("▶", cx + 2f, ctrlY + 2f, playIcon)

        val secPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isStory) 34f else 28f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("⏮", cx - (if (isStory) 110f else 90f), ctrlY + 2f, secPaint)
        canvas.drawText("⏭", cx + (if (isStory) 110f else 90f), ctrlY + 2f, secPaint)

        val smallCtrlPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 255, 255, 255)
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("⇄", cx - (if (isStory) 220f else 180f), ctrlY, smallCtrlPaint)
        canvas.drawText("🔁", cx + (if (isStory) 220f else 180f), ctrlY, smallCtrlPaint)

        // 4. Tombol pintasan senter & kamera di bagian bawah layar kunci
        if (options.format != PosterFormat.SQUARE) {
            val btnY = if (isStory) 1805f else 1265f
            val btnRadius = if (isStory) 32f else 28f
            val flashX = cardRect.left + 24f
            val flashBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(160, 44, 44, 52) }
            canvas.drawCircle(flashX, btnY, btnRadius, flashBg)

            val iconPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = if (isStory) 24f else 20f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("🔦", flashX, btnY + (if (isStory) 8f else 7f), iconPaint)

            val camX = cardRect.right - 24f
            canvas.drawCircle(camX, btnY, btnRadius, flashBg)
            canvas.drawText("📷", camX, btnY + (if (isStory) 8f else 7f), iconPaint)
        }

        // Garis home indicator iOS di paling bawah
        val pillY = height - (if (isStory) 28f else 20f)
        val pillW = if (isStory) 190f else 150f
        val pillH = 6f
        val homePill = RectF((width - pillW) / 2f, pillY, (width + pillW) / 2f, pillY + pillH)
        canvas.drawRoundRect(homePill, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, 255, 255, 255) })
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

    suspend fun save(context: Context, bitmap: Bitmap, format: ExportFormat = ExportFormat.PNG) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val ext = format.ext
        val mime = format.mime
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Serenade-poster-${UUID.randomUUID()}.$ext")
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Serenade")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { stream ->
                val comp = if (format == ExportFormat.JPEG) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                val quality = if (format == ExportFormat.JPEG) 95 else 100
                check(bitmap.compress(comp, quality, stream))
            }
            val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            check(resolver.update(uri, ready, null, null) > 0)
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    suspend fun share(context: Context, bitmap: Bitmap, song: Song, format: ExportFormat = ExportFormat.PNG) {
        val uri = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "recap").apply { mkdirs() }
            val ext = format.ext
            val file = File(dir, "poster-${UUID.randomUUID()}.$ext")
            file.outputStream().use { stream ->
                val comp = if (format == ExportFormat.JPEG) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                val quality = if (format == ExportFormat.JPEG) 95 else 100
                check(bitmap.compress(comp, quality, stream))
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        withContext(Dispatchers.Main) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = format.mime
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
