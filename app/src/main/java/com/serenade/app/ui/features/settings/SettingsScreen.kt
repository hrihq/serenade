package com.serenade.app.ui.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.ui.components.pressClickable
import com.serenade.app.ui.theme.LiquidAccentColor
import com.serenade.app.ui.theme.ThemeState
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Pengaturan bergaya kartu berkelompok: akun, tampilan, tentang. */
@Composable
fun SettingsScreen(
    themeState: ThemeState,
    loggedIn: Boolean,
    accountName: String = "",
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            Text(
                "Pengaturan",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }

        // ── Akun ──
        SettingsSection(title = "Akun", icon = { Icon(Icons.Rounded.AccountCircle, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(MiuixTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (loggedIn) (accountName.ifBlank { "Terhubung dengan Google" }) else "Tanpa akun",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        if (loggedIn) "Rekomendasi mengikuti selera Anda" else "Katalog penuh, tanpa sinkronisasi",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (loggedIn) MiuixTheme.colorScheme.surfaceContainerHigh
                            else MiuixTheme.colorScheme.primary,
                        )
                        .pressClickable(if (loggedIn) onLogout else onLogin)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        if (loggedIn) "Keluar" else "Masuk",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (loggedIn) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.onPrimary,
                    )
                }
            }
        }

        // ── Tampilan ──
        SettingsSection(title = "Tampilan", icon = { Icon(Icons.Rounded.Palette, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.DarkMode,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        "Mode tampilan",
                        modifier = Modifier.padding(start = 8.dp).weight(1f),
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MiuixTheme.colorScheme.surfaceContainerHigh).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(null to "Sistem", false to "Terang", true to "Gelap").forEach { (value, label) ->
                        val selected = themeState.dark == value
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (selected) MiuixTheme.colorScheme.surfaceContainer else Color.Transparent)
                                .pressClickable(onClick = { themeState.selectDark(value) })
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    "Warna aksen",
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiquidAccentColor.entries.forEach { accent ->
                        val selected = themeState.accent == accent
                        val swatch = accent.seedColor()
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .then(
                                    if (swatch != null) Modifier.background(swatch)
                                    else Modifier.background(
                                        Brush.sweepGradient(
                                            listOf(
                                                Color(0xFF3482FF), Color(0xFF6750A4),
                                                Color(0xFF356A35), Color(0xFF8B4F23), Color(0xFF3482FF),
                                            ),
                                        ),
                                    ),
                                )
                                .then(
                                    if (selected) Modifier.border(2.5.dp, MiuixTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier,
                                )
                                .pressClickable(onClick = { themeState.selectAccent(accent) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = accent.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    themeState.accent.label,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        // ── Tentang ──
        SettingsSection(title = "Tentang", icon = { Icon(Icons.Rounded.Info, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AboutRow("Serenade", "Versi ${com.serenade.app.BuildConfig.VERSION_NAME}")
                AboutRow("Sumber musik", "YouTube Music")
                AboutRow("Lirik", "lrclib.net")
                AboutRow("Resolusi stream", "NewPipeExtractor")
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    icon: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        ) {
            icon()
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer),
        ) {
            content()
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.5.sp, color = MiuixTheme.colorScheme.onSurface)
        Text(value, fontSize = 13.5.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}