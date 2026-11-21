package com.serenade.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HeaderSurface(modifier: Modifier, shape: Shape) {
    Box(modifier.clip(shape).background(MiuixTheme.colorScheme.surfaceContainerHigh)
        .border(0.5.dp, MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape))
}
