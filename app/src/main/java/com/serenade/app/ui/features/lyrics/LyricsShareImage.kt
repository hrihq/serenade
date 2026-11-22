package com.serenade.app.ui.features.lyrics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.content.FileProvider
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
    GLASS("Glass"), SOLID("Solid"), LIQUID_MIUIX("Liquid Glass Miuix"), GRADIENT("Gradient"),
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
            context.startActivity(Intent.createChooser(send, "Bagikan lirik").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    suspend fun render(
        lines: List<String>,
        title: String,
        artist: String,
        accent: Int,
        options: LyricsShareOptions,
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = 1080
        val height = options.format.height
        val story = options.format == LyricsShareFormat.STORY
        val color = accent or (0xFF shl 24)
        val dark = options.background != LyricsShareBackground.SOLID
        val ink = if (dark) Color.WHITE else Color.rgb(40, 30, 43)
        val muted = if (dark) Color.rgb(224, 215, 230) else Color.rgb(104, 85, 105)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (options.background) {
            LyricsShareBackground.SOLID -> {
                canvas.drawColor(Color.rgb(250, 246, 249))
            }
            LyricsShareBackground.GRADIENT -> {
                paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                    ColorUtils.blendARGB(color, Color.rgb(32, 24, 49), 0.16f),
                    ColorUtils.blendARGB(color, Color.rgb(227, 132, 193), 0.34f), Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                paint.shader = null
            }
            LyricsShareBackground.GLASS, LyricsShareBackground.LIQUID_MIUIX -> {
                paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                    ColorUtils.blendARGB(color, Color.rgb(28, 24, 47), 0.40f),
                    ColorUtils.blendARGB(color, Color.rgb(115, 67, 120), 0.52f), Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                paint.shader = null
                paint.color = ColorUtils.setAlphaComponent(Color.WHITE, 24)
                canvas.drawCircle(width * 0.88f, height * 0.10f, width * 0.42f, paint)
                canvas.drawCircle(width * 0.04f, height * 0.88f, width * 0.38f, paint)
            }
        }

        val margin = if (story) 72f else 64f
        val top = if (story) 200f else 80f
        val bottom = if (story) height - 200f else height - 80f
        val card = RectF(margin, top, width - margin, bottom)
        val cardRadius = 52f
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = when (options.background) {
                LyricsShareBackground.SOLID -> Color.WHITE
                LyricsShareBackground.GLASS -> ColorUtils.setAlphaComponent(Color.WHITE, 42)
                LyricsShareBackground.LIQUID_MIUIX -> ColorUtils.setAlphaComponent(Color.WHITE, 54)
                LyricsShareBackground.GRADIENT -> ColorUtils.setAlphaComponent(Color.WHITE, 36)
            }
            setShadowLayer(32f, 0f, 16f, ColorUtils.setAlphaComponent(Color.BLACK, if (dark) 55 else 22))
        }
        canvas.drawRoundRect(card, cardRadius, cardRadius, cardPaint)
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
        val innerPad = 60f
        val contentWidth = (card.width() - innerPad * 2f).toInt()
        val textLeft = card.left + innerPad

        // ── Header di dalam kartu: Judul lagu & Artis ──
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = ink
            textSize = if (story) 40f else 32f
            typeface = Typeface.create(family, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = muted
            textSize = if (story) 28f else 22f
            typeface = family
            textAlign = Paint.Align.LEFT
        }
        val headerY = card.top + (if (story) 84f else 68f)
        canvas.drawText(ellipsize(title, titlePaint, contentWidth.toFloat()), textLeft, headerY, titlePaint)
        canvas.drawText(ellipsize(artist, artistPaint, contentWidth.toFloat()), textLeft, headerY + (if (story) 44f else 36f), artistPaint)

        val dividerY = headerY + (if (story) 72f else 58f)
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (dark) ColorUtils.setAlphaComponent(Color.WHITE, 26) else ColorUtils.setAlphaComponent(Color.BLACK, 20)
            strokeWidth = 2f
        }
        canvas.drawLine(textLeft, dividerY, card.right - innerPad, dividerY, divPaint)

        // ── Footer di dalam kartu: watermark branding ──
        val footerY = card.bottom - (if (story) 48f else 38f)
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = muted
            textSize = if (story) 24f else 19f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("♫ Serenade", card.right - innerPad, footerY, brandPaint)

        // ── Body lirik di dalam kartu: Rata kiri, ukuran proporsional, di tengah kartu ──
        val selectedText = lines.joinToString("\n").ifBlank { "Pilih lirik untuk dibagikan" }
        val count = lines.size.coerceAtLeast(1)
        val lyricSize = when {
            count <= 3 -> if (story) 56f else 44f
            count <= 6 -> if (story) 48f else 38f
            count <= 10 -> if (story) 42f else 33f
            else -> if (story) 36f else 28f
        }
        val maxLines = if (story) 16 else 9

        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = ink
            textSize = lyricSize
            typeface = Typeface.create(family, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val layout = StaticLayout.Builder.obtain(selectedText, 0, selectedText.length, lyricPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(if (story) 18f else 12f, 1.05f)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val availableTop = dividerY + (if (story) 36f else 26f)
        val availableBottom = footerY - (if (story) 44f else 32f)
        val availableHeight = availableBottom - availableTop
        val lyricTop = if (layout.height < availableHeight) {
            availableTop + (availableHeight - layout.height) / 2f
        } else {
            availableTop
        }

        canvas.save()
        canvas.translate(textLeft, lyricTop)
        layout.draw(canvas)
        canvas.restore()
        bitmap
    }

    private fun ellipsize(value: String, paint: TextPaint, width: Float): String =
        TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString()
}
