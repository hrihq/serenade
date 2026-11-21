package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException

internal class ShareCardStyle(accent: Int) {
    val ink: Int = Color.rgb(51, 28, 48)
    val muted: Int = Color.rgb(117, 86, 109)
    val highlight: Int = ColorUtils.blendARGB(accent or (0xFF shl 24), ink, 0.65f)
    private val blush = ColorUtils.blendARGB(Color.rgb(255, 224, 241), accent or (0xFF shl 24), 0.10f)

    fun background(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 1080f, 1920f, Color.rgb(255, 246, 250), blush, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, 1080f, 1920f, paint)
        paint.shader = null
        paint.color = ColorUtils.setAlphaComponent(highlight, 16)
        canvas.drawCircle(1040f, 120f, 420f, paint)
        canvas.drawCircle(-100f, 1690f, 430f, paint)
        paint.color = ColorUtils.setAlphaComponent(Color.WHITE, 160)
        canvas.drawCircle(990f, 1850f, 350f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = ColorUtils.setAlphaComponent(highlight, 28)
        for (radius in 230..430 step 48) canvas.drawCircle(1080f, 80f, radius.toFloat(), paint)
    }

    fun panel(canvas: Canvas, bounds: RectF, radius: Float = 40f) {
        canvas.drawRoundRect(bounds, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(Color.WHITE, 205)
            setShadowLayer(24f, 0f, 12f, ColorUtils.setAlphaComponent(highlight, 14))
        })
    }

    fun text(size: Float, color: Int = ink, bold: Boolean = false): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(if (bold) "sans-serif" else "sans-serif-medium", if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    fun line(canvas: Canvas, value: String, x: Float, baseline: Float, width: Float, paint: TextPaint) {
        canvas.drawText(TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString(), x, baseline, paint)
    }

    fun title(canvas: Canvas, value: String, x: Float, top: Float, width: Int, size: Float) {
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, text(size, bold = true), width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
            .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(8f, 1f).build()
        canvas.save()
        canvas.translate(x, top)
        layout.draw(canvas)
        canvas.restore()
    }

    suspend fun artwork(context: Context, url: String, size: Int): Bitmap? = try {
        Coil.imageLoader(context).execute(ImageRequest.Builder(context).data(url).allowHardware(false).size(size).build()).drawable?.toBitmap()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }

    fun cover(canvas: Canvas, bitmap: Bitmap?, bounds: RectF, radius: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (bitmap != null) {
            val scale = maxOf(bounds.width() / bitmap.width, bounds.height() / bitmap.height)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(bounds.left + (bounds.width() - bitmap.width * scale) / 2f, bounds.top + (bounds.height() - bitmap.height * scale) / 2f)
            }
            paint.shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
        } else paint.color = blush
        canvas.drawRoundRect(bounds, radius, radius, paint)
        if (bitmap == null) {
            val centerX = bounds.centerX()
            val centerY = bounds.centerY()
            val unit = bounds.width() / 8f
            paint.shader = null
            paint.color = highlight
            canvas.drawRoundRect(RectF(centerX, centerY - unit, centerX + unit / 5f, centerY + unit), unit / 10f, unit / 10f, paint)
            canvas.drawOval(RectF(centerX - unit, centerY + unit / 2f, centerX + unit / 5f, centerY + unit * 1.4f), paint)
        }
    }
}
