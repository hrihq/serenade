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

        val margin = 76f
        val top = if (story) 250f else 120f
        val bottom = if (story) height - 260f else height - 180f
        val card = RectF(margin, top, width - margin, bottom)
        val cardRadius = if (options.background == LyricsShareBackground.LIQUID_MIUIX) 64f else 42f
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = when (options.background) {
                LyricsShareBackground.SOLID -> Color.WHITE
                LyricsShareBackground.GLASS -> ColorUtils.setAlphaComponent(Color.WHITE, 42)
                LyricsShareBackground.LIQUID_MIUIX -> ColorUtils.setAlphaComponent(Color.WHITE, 54)
                LyricsShareBackground.GRADIENT -> ColorUtils.setAlphaComponent(Color.WHITE, 35)
            }
            setShadowLayer(30f, 0f, 16f, ColorUtils.setAlphaComponent(Color.BLACK, 42))
        }
        canvas.drawRoundRect(card, cardRadius, cardRadius, cardPaint)
        if (options.background == LyricsShareBackground.LIQUID_MIUIX || options.background == LyricsShareBackground.GLASS) {
            val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(card.left, card.top, card.right, card.top + card.height() * 0.42f,
                    ColorUtils.setAlphaComponent(Color.WHITE, if (options.background == LyricsShareBackground.LIQUID_MIUIX) 82 else 50),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(card, cardRadius, cardRadius, Path.Direction.CW) })
            canvas.drawRect(card, sheen)
            canvas.restore()
        }

        val family = options.font.family?.let { Typeface.create(it, Typeface.NORMAL) } ?: Typeface.DEFAULT
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = muted
            textSize = if (story) 28f else 22f
            typeface = Typeface.create(family, Typeface.BOLD)
        }
        canvas.drawText("LYRIC MOMENT", margin + 38f, if (story) 164f else 74f, labelPaint)

        val selectedText = lines.joinToString("\n").ifBlank { "Pilih lirik untuk dibagikan" }
        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = ink
            textSize = if (story) 58f else 44f
            typeface = family
            textAlign = Paint.Align.CENTER
        }
        val maxLines = if (story) 15 else 8
        val layout = StaticLayout.Builder.obtain(selectedText, 0, selectedText.length, lyricPaint, (card.width() - 112f).toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setLineSpacing(if (story) 16f else 12f, 1.0f)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        val lyricTop = card.centerY() - layout.height / 2f
        canvas.save()
        canvas.translate(card.left + 56f, lyricTop)
        layout.draw(canvas)
        canvas.restore()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = ink
            textSize = if (story) 32f else 26f
            typeface = Typeface.create(family, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = muted
            textSize = if (story) 26f else 21f
            typeface = family
        }
        val footerY = height - if (story) 150f else 108f
        canvas.drawText(ellipsize(title, titlePaint, width - margin * 2), margin, footerY, titlePaint)
        canvas.drawText(ellipsize(artist, artistPaint, width - margin * 2), margin, footerY + if (story) 44f else 34f, artistPaint)
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = muted
            textSize = if (story) 23f else 19f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("SERENADE", width - margin, height - 48f, brandPaint)
        bitmap
    }

    private fun ellipsize(value: String, paint: TextPaint, width: Float): String =
        TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString()
}
