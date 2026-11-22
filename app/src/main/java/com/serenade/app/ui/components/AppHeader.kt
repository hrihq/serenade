package com.serenade.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AppHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onRecap: () -> Unit,
    onHistory: () -> Unit,
    onListenTogether: () -> Unit,
) {
    var menuOpen by remember(title) { mutableStateOf(false) }
    val foreground = MiuixTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth()) {
        HeaderSurface(Modifier.matchParentSize(), RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                HeaderSurface(Modifier.matchParentSize(), CircleShape, isControl = true)
                IconButton(onClick = onBack, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", Modifier.size(26.dp), tint = foreground)
                }
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, modifier = Modifier.fillMaxWidth().semantics { heading() }, color = foreground,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, modifier = Modifier.fillMaxWidth(), color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                HeaderSurface(Modifier.matchParentSize(), CircleShape, isControl = true)
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.MoreVert, "Menu $title", Modifier.size(26.dp), tint = foreground)
                }
                HeaderMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    onSettings = onSettings,
                    onRecap = onRecap,
                    onHistory = onHistory,
                    onListenTogether = onListenTogether,
                )
            }
        }
    }
}

@Composable
private fun HeaderMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSettings: () -> Unit,
    onRecap: () -> Unit,
    onHistory: () -> Unit,
    onListenTogether: () -> Unit,
) {
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = expanded
    if (!expanded && !visibility.currentState && visibility.isIdle) return

    val offset = with(LocalDensity.current) { IntOffset(0, 58.dp.roundToPx()) }
    val origin = TransformOrigin(if (LocalLayoutDirection.current == LayoutDirection.Ltr) 0.89f else 0.11f, 0f)
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val actions = listOf(
        Triple("Pengaturan", Icons.Rounded.Settings, onSettings),
        Triple("Listen Together", Icons.Rounded.People, onListenTogether),
        Triple("Recap musik", Icons.Rounded.BarChart, onRecap),
        Triple("Riwayat putar", Icons.Rounded.History, onHistory),
    )

    Popup(
        alignment = Alignment.TopEnd,
        offset = offset,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, clippingEnabled = true),
    ) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(tween(160)) + scaleIn(
                initialScale = 0.76f,
                transformOrigin = origin,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = 320f),
            ),
            exit = fadeOut(tween(130)) + scaleOut(
                targetScale = 0.88f,
                transformOrigin = origin,
                animationSpec = tween(140),
            ),
        ) {
            Column(
                Modifier
                    .widthIn(min = 196.dp)
                    .shadow(16.dp, shape)
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.surfaceContainerHighest.copy(alpha = 0.94f),
                                colors.surfaceContainer.copy(alpha = 0.96f),
                            )
                        )
                    )
                    .border(1.dp, colors.onSurface.copy(alpha = 0.14f), shape)
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for ((label, icon, action) in actions) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .pressClickable(onClick = { onDismiss(); action() })
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, null, modifier = Modifier.size(16.dp), tint = colors.primary)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            label,
                            color = colors.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
