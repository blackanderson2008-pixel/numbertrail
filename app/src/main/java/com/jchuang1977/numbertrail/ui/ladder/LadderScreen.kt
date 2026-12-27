package com.jchuang1977.numbertrail.ui.ladder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jchuang1977.numbertrail.R
import com.jchuang1977.numbertrail.domain.model.AppSettings
import com.jchuang1977.numbertrail.domain.model.BoardThemeId
import com.jchuang1977.numbertrail.domain.model.LadderRank
import com.jchuang1977.numbertrail.domain.model.ThemeMode
import com.jchuang1977.numbertrail.domain.model.UserProgress
import com.jchuang1977.numbertrail.ui.common.titleRes
import com.jchuang1977.numbertrail.ui.theme.CrownGold
import com.jchuang1977.numbertrail.ui.theme.boardPaletteFor

@Composable
fun LadderScreen(
    progress: UserProgress,
    settings: AppSettings,
    onSelectBoardTheme: (BoardThemeId) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentRank = progress.rank
    val nextRank = LadderRank.nextRank(currentRank)
    val darkPreview = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Text(
                text = stringResource(R.string.ladder_title),
                style = MaterialTheme.typography.headlineMedium
            )
        }

        // Current Rank Hero
        item(key = "rank_card") {
            val fraction = if (nextRank == null) 1f else {
                ((progress.ladderLp - currentRank.minLp).toFloat() / (nextRank.minLp - currentRank.minLp).toFloat())
                    .coerceIn(0f, 1f)
            }
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = CrownGold,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(currentRank.titleRes()),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.ladder_lp_format, progress.ladderLp),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (nextRank != null) {
                            stringResource(
                                R.string.ladder_next_rank,
                                (nextRank.minLp - progress.ladderLp).coerceAtLeast(0),
                                stringResource(nextRank.titleRes())
                            )
                        } else {
                            stringResource(R.string.ladder_max_rank)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Career stats row
        item(key = "stats") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ladder_stats_header),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBox(
                        label = stringResource(R.string.ladder_stat_solved),
                        value = "${progress.totalSolved}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = stringResource(R.string.ladder_stat_best_streak),
                        value = "${progress.bestStreak}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = stringResource(R.string.ladder_stat_perfect),
                        value = "${progress.perfectSolved}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Board Themes Collection
        item(key = "themes_header") {
            Text(
                text = stringResource(R.string.ladder_themes_header),
                style = MaterialTheme.typography.titleMedium
            )
        }
        item(key = "themes_row") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(BoardThemeId.entries, key = { it.name }) { themeId ->
                    val unlocked = themeId in progress.unlockedThemes
                    val active = settings.boardTheme == themeId
                    val requiredRank = LadderRank.entries.firstOrNull { it.unlockedTheme == themeId }
                    val palette = boardPaletteFor(themeId, darkPreview)

                    Card(
                        onClick = { if (unlocked) onSelectBoardTheme(themeId) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (active) 2.dp else 1.dp,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.width(168.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            // Mini palette swatch preview
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.trayBackground)
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .clip(CircleShape)
                                        .background(Brush.horizontalGradient(listOf(palette.trailStart, palette.trailEnd)))
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(themeId.titleRes()),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            when {
                                active -> Text(
                                    text = stringResource(R.string.ladder_theme_active),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                unlocked -> Text(
                                    text = stringResource(R.string.ladder_theme_apply),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = requiredRank?.let {
                                            stringResource(R.string.ladder_theme_locked, stringResource(it.titleRes()))
                                        } ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Ladder Ranks Roadmap
        item(key = "ranks_header") {
            Text(
                text = stringResource(R.string.ladder_ranks_header),
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(LadderRank.entries, key = { it.name }) { tier ->
            val reached = progress.ladderLp >= tier.minLp
            val isCurrent = tier == currentRank
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (reached) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(tier.titleRes()),
                                style = MaterialTheme.typography.titleSmall
                            )
                            tier.unlockedTheme?.let { unlockedTheme ->
                                Text(
                                    text = stringResource(unlockedTheme.titleRes()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.ladder_lp_format, tier.minLp),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
