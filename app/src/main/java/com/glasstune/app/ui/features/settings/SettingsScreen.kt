package com.glasstune.app.ui.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasstune.app.ui.theme.LiquidAccentColor
import com.glasstune.app.ui.theme.ThemeState
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(themeState: ThemeState, onClose: () -> Unit) {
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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = MiuixTheme.colorScheme.onSurface)
            }
            Text("Pengaturan", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
        }

        Text(
            "Mode tampilan",
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
        )
        FlowRow(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(null to "Ikut sistem", false to "Terang", true to "Gelap").forEach { (value, label) ->
                FilterChip(
                    selected = themeState.dark == value,
                    onClick = { themeState.selectDark(value) },
                    label = { Text(label, fontSize = 13.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MiuixTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MiuixTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        Text(
            "Warna aksen",
            modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
        )
        FlowRow(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidAccentColor.entries.forEach { accent ->
                FilterChip(
                    selected = themeState.accent == accent,
                    onClick = { themeState.selectAccent(accent) },
                    label = { Text(accent.label, fontSize = 13.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MiuixTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MiuixTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        Text(
            "GlassTune memutar musik dari katalog YouTube Music (streaming, tanpa login). " +
                "Lirik oleh lrclib.net. Resolusi stream: NewPipeExtractor.",
            modifier = Modifier.padding(20.dp),
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}