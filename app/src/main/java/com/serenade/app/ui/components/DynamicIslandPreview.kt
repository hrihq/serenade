package com.serenade.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.Song
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Konten Dynamic Island liquid glass yang mengapung di bagian atas layar
 * saat lagu yang sedang diputar hampir selesai, memberi tahu lagu berikutnya.
 */
@Composable
fun DynamicIslandContent(
    song: Song,
    secondsLeft: Int,
    onClick: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth(0.92f)
            .height(54.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(url = song.thumbnail, size = 36.dp, corner = 12.dp)
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "BERIKUTNYA • ${secondsLeft}d",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
                letterSpacing = 0.5.sp,
            )
            Text(
                text = song.title,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                fontSize = 11.sp,
                color = colors.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onSkip,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                Icons.Rounded.SkipNext,
                contentDescription = "Lewati sekarang",
                tint = colors.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
