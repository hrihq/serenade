package com.serenade.app.ui.features.update

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.serenade.app.data.ApkInstaller
import com.serenade.app.data.OtaChecker
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Popup saat aplikasi dibuka: update baru (dengan changelog + unduh) atau
 * "apa baru" sekali setelah berhasil memperbarui. Muncul dengan animasi.
 */
@Composable
fun UpdatePopup() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ota", Context.MODE_PRIVATE) }
    val current = com.serenade.app.BuildConfig.VERSION_NAME
    var update by remember { mutableStateOf<OtaChecker.Status.UpdateAvailable?>(null) }
    var notes by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(ApkInstaller.savedProgress(context)) }
    var downloading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val s = OtaChecker.check(context)
        if (s is OtaChecker.Status.UpdateAvailable && prefs.getString("popupVersion", "") != s.latest) {
            update = s
            shown = true
        } else if (prefs.getString("seenVersion", "") != current) {
            prefs.edit().putString("seenVersion", current).apply()
            val body = OtaChecker.currentReleaseNotes(context)
            if (body.isNotBlank()) {
                notes = body
                shown = true
            }
        }
    }

    if (!shown) return
    val u = update
    val changelog = if (u != null) u.changelog else notes
    val animated by animateFloatAsState(targetValue = progress, animationSpec = tween(280), label = "otaProgress")
    val dismiss = {
        u?.let { prefs.edit().putString("popupVersion", it.latest).apply() }
        shown = false
    }

    Dialog(onDismissRequest = dismiss) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(320)) + scaleIn(initialScale = 0.92f, animationSpec = tween(320)),
            exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200)),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                    .padding(22.dp),
            ) {
                Text(
                    if (u != null) "Pembaruan tersedia" else "Serenade v$current",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Text(
                    if (u != null) "Versi terbaru ${u.latest}" else "Yang baru di versi ini",
                    fontSize = 12.5.sp,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 3.dp),
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 14.dp),
                ) {
                    Text(
                        changelog.trim().lines().filter { it.isNotBlank() }.take(14).joinToString("\n"),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (u != null) {
                    if (downloading || progress > 0f) {
                        LinearProgressIndicator(
                            progress = { animated },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MiuixTheme.colorScheme.primary,
                        )
                        Text(
                            "Mengunduh ${(animated * 100).toInt()}%",
                            fontSize = 11.5.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (error != null) {
                        Text(
                            error!!,
                            fontSize = 11.5.sp,
                            color = MiuixTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(MiuixTheme.colorScheme.surfaceContainer)
                            .clickable { dismiss() }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Nanti", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onSurface)
                    }
                    if (u != null) {
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (downloading) MiuixTheme.colorScheme.surfaceContainer else MiuixTheme.colorScheme.primary)
                                .clickable {
                                    if (downloading || u == null) return@clickable
                                    downloading = true
                                    progress = ApkInstaller.savedProgress(context)
                                    val apkUrl = u.apkUrl
                                    scope.launch {
                                        error = ApkInstaller.downloadAndInstall(context, apkUrl) { pct ->
                                            progress = (pct / 100f).coerceIn(0f, 1f)
                                        }
                                        downloading = false
                                    }
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (downloading) "Mengunduh..." else "Unduh & pasang",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (downloading) MiuixTheme.colorScheme.onSurface
                                    else MiuixTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}
