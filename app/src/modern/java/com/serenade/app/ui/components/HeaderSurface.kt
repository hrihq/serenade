package com.serenade.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.serenade.app.glass.LocalGlassBackdrop
import com.serenade.app.glass.liquidGlass
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HeaderSurface(modifier: Modifier, shape: Shape) {
    Box(modifier.liquidGlass(
        backdrop = LocalGlassBackdrop.current,
        shape = shape,
        blurRadius = 20.dp,
        refraction = false,
        surfaceTint = MiuixTheme.colorScheme.surface.copy(alpha = 0.60f),
        grainAlpha = 0.04f,
    ).border(0.5.dp, MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape))
}
