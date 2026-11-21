package com.serenade.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.serenade.app.glass.LocalGlassBackdrop
import com.serenade.app.glass.liquidGlass
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HeaderSurface(modifier: Modifier, shape: Shape, isControl: Boolean = false) {
    val colors = MiuixTheme.colorScheme
    val tint = if (isControl) {
        Brush.verticalGradient(listOf(colors.onSurface.copy(alpha = 0.12f), colors.onSurface.copy(alpha = 0.04f)))
    } else {
        Brush.verticalGradient(
            0f to colors.surface.copy(alpha = 0.72f),
            0.65f to colors.surface.copy(alpha = 0.50f),
            1f to colors.surface.copy(alpha = 0.25f),
        )
    }
    val glass = if (isControl) modifier else modifier.liquidGlass(
        backdrop = LocalGlassBackdrop.current,
        shape = shape,
        blurRadius = 20.dp,
        refraction = false,
        surfaceTint = colors.surface.copy(alpha = 0.10f),
        grainAlpha = 0f,
    )
    Box(glass.background(tint, shape)
        .border(0.5.dp, colors.onSurface.copy(alpha = if (isControl) 0.18f else 0.08f), shape))
}
