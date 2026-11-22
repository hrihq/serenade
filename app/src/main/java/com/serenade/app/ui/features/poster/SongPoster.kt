package com.serenade.app.ui.features.poster

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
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
    AESTHETIC("Aesthetic Light"),
    MIDNIGHT("Midnight Dark"),
    VINYL("Vinyl Disc"),
    EDITORIAL("Editorial"),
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

        val bitmap = Bitmap.createBitmap(options.format.width, options.format.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // ── 1. Latar Belakang Poster ──
        val isAesthetic = options.design == PosterDesign.AESTHETIC
        val isDark = options.design == PosterDesign.MIDNIGHT || options.design == PosterDesign.VINYL

        val bgStart = when (options.design) {
            PosterDesign.AESTHETIC -> Color.rgb(247, 244, 239)
            PosterDesign.MIDNIGHT -> Color.rgb(18, 14, 26)
            PosterDesign.VINYL -> Color.rgb(15, 13, 20)
            PosterDesign.EDITORIAL -> Color.rgb(246, 241, 232)
        }
        val bgEnd = when (options.design) {
            PosterDesign.AESTHETIC -> Color.rgb(238, 233, 226)
            PosterDesign.MIDNIGHT -> Color.rgb(46, 22, 52)
            PosterDesign.VINYL -> Color.rgb(28, 22, 36)
            PosterDesign.EDITORIAL -> Color.rgb(230, 222, 210)
        }
        paint.shader = LinearGradient(0f, 0f, width, height, bgStart, bgEnd, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null

        // Pendar lembut warna aksen di latar belakang
        paint.color = ColorUtils.setAlphaComponent(accentColor, if (isDark) 35 else 22)
        canvas.drawCircle(width * 0.84f, height * 0.15f, width * 0.44f, paint)

        if (options.design == PosterDesign.EDITORIAL) {
            renderEditorialCard(canvas, song, artwork, options, width, height, style)
        } else {
            renderFloatingPlayerCard(canvas, song, artwork, options, width, height, accentColor, isAesthetic, isDark, style)
        }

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
