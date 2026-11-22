package com.serenade.app.ui.features.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.PlayEvent
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Kartu Hadiah Streak Mendengarkan (Listening Streak Rewards).
 * Memberikan reward badge progresif sesuai konsistensi mendengarkan musik.
 */
@Composable
fun ListeningStreakRewardsCard(
    events: List<PlayEvent>,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val days = remember(events, zone) {
        events.mapTo(HashSet()) { Instant.ofEpochMilli(it.atMs).atZone(zone).toLocalDate() }
    }
    val listenedToday = today in days
    val streak = remember(days, today) {
        var day = if (listenedToday) today else today.minusDays(1)
        var count = 0
        while (day in days) {
            count++
            day = day.minusDays(1)
        }
        count
    }

    val (tierTitle, rewardName, targetDays, badgeIcon, badgeGradient) = when {
        streak >= 14 -> Quintuple(
            "Sonic Virtuoso",
            "VIP Hi-Res Engine & Master Badge",
            30,
            Icons.Rounded.WorkspacePremium,
            listOf(Color(0xFF8A2387), Color(0xFFE94057), Color(0xFFF27121)),
        )
        streak >= 7 -> Quintuple(
            "Melophile Master",
            "Hi-Fi FLAC & Gold Soundstage",
            14,
            Icons.Rounded.EmojiEvents,
            listOf(Color(0xFFFFB300), Color(0xFFF57C00)),
        )
        streak >= 3 -> Quintuple(
            "Rhythm Enthusiast",
            "Dynamic Island Glow & Equalizer",
            7,
            Icons.Rounded.MilitaryTech,
            listOf(Color(0xFF00B4DB), Color(0xFF0083B0)),
        )
        else -> Quintuple(
            "Rookie Listener",
            "Akses Audio Jernih 320kbps",
            3,
            Icons.Rounded.CardGiftcard,
            listOf(Color(0xFF56B881), Color(0xFF2E7D32)),
        )
    }

    val progress = (streak.toFloat() / targetDays.toFloat()).coerceIn(0.08f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "rewardProg",
    )

    val colors = MiuixTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainer)
            .border(1.dp, colors.onSurface.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .padding(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(badgeGradient)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(badgeIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tierTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.primary.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                "$streak Hari",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        rewardName,
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Hadiah tier berikutnya: $targetDays hari",
                fontSize = 11.5.sp,
                color = colors.onSurfaceVariantSummary,
            )
            Text(
                "${(progress * 100).toInt()}%",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = colors.primary,
            trackColor = colors.onSurface.copy(alpha = 0.08f),
        )
    }
}

private data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
)
