package com.serenade.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AppHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onRecap: () -> Unit,
    onHistory: () -> Unit,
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
                HeaderSurface(Modifier.matchParentSize(), CircleShape)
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
                HeaderSurface(Modifier.matchParentSize(), CircleShape)
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.MoreVert, "Menu $title", Modifier.size(26.dp), tint = foreground)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Pengaturan") }, leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                        onClick = { menuOpen = false; onSettings() })
                    DropdownMenuItem(text = { Text("Recap musik") }, leadingIcon = { Icon(Icons.Rounded.BarChart, null) },
                        onClick = { menuOpen = false; onRecap() })
                    DropdownMenuItem(text = { Text("Riwayat putar") }, leadingIcon = { Icon(Icons.Rounded.History, null) },
                        onClick = { menuOpen = false; onHistory() })
                }
            }
        }
    }
}
