package com.serenade.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** One quiet reveal, followed by a fade directly into the already composed content. */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val reveal = remember { Animatable(0f) }
    val opacity = remember { Animatable(1f) }
    val finished by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        coroutineScope {
            launch { reveal.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
            // Animatable obeys the system animation-duration scale, including animations off.
            launch { opacity.animateTo(1f, tween(720)) }
        }
        opacity.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        finished()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = opacity.value }.background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_splash_static), contentDescription = null, tint = Color.White,
            modifier = Modifier.size(132.dp).graphicsLayer {
                alpha = 0.65f + 0.35f * reveal.value
                scaleX = 0.97f + 0.03f * reveal.value
                scaleY = scaleX
            },
        )
        Text(
            "SERENADE", color = Color.White.copy(alpha = 0.85f),
            fontSize = 17.sp, fontWeight = FontWeight.Medium, letterSpacing = 5.sp,
            modifier = Modifier.align(Alignment.Center).offset(y = 108.dp)
                .graphicsLayer { alpha = reveal.value },
        )
    }
}
