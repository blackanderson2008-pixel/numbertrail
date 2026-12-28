package com.jchuang1977.numbertrail.ui.daily

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jchuang1977.numbertrail.R
import com.jchuang1977.numbertrail.domain.daily.DailyChallengeFactory
import com.jchuang1977.numbertrail.domain.daily.DailyStageMeta
import com.jchuang1977.numbertrail.domain.model.DailyDayRecord
import com.jchuang1977.numbertrail.domain.model.DailyStageRecord
import com.jchuang1977.numbertrail.domain.model.LadderRank
import com.jchuang1977.numbertrail.domain.model.PendingStreakRescue
import com.jchuang1977.numbertrail.domain.model.UserProgress
import com.jchuang1977.numbertrail.ui.common.buildDailyShareText
import com.jchuang1977.numbertrail.ui.common.findActivity
import com.jchuang1977.numbertrail.ui.common.formatDuration
import com.jchuang1977.numbertrail.ui.common.shareText
import com.jchuang1977.numbertrail.ui.common.titleRes
import com.jchuang1977.numbertrail.ui.theme.CrownGold
import com.jchuang1977.numbertrail.ui.theme.StreakFlameEnd
import com.jchuang1977.numbertrail.ui.theme.StreakFlameStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DailyHubScreen(
    progress: UserProgress,
    selectedDate: LocalDate,
    snackbarMessageRes: Int?,
    onConsumeSnackbar: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onWatchAdToRescueStreak: (android.app.Activity?) -> Unit,
    onDismissStreakRescue: () -> Unit,
    onPlayStage: (LocalDate, Int) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val stages = remember(selectedDate) { DailyChallengeFactory.stageMetasForDate(selectedDate) }
    val dateIso = selectedDate.toString()
    val dayRecord = progress.dailyRecords[dateIso]
    val recentDates = remember(today) { (0L..13L).map { today.minusDays(it) } }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarText = snackbarMessageRes?.let { stringResource(it) }

    LaunchedEffect(snackbarText) {
        if (snackbarText != null) {
            snackbarHostState.showSnackbar(snackbarText)
            onConsumeSnackbar()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.daily_title),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = stringResource(R.string.daily_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.settings_title)
                        )
                    }
                }
            }

            // One-day Streak Rescue Card when yesterday was missed
            val pendingRescue = progress.pendingStreakRescue
            if (pendingRescue != null && pendingRescue.expiresOnDateIso == today.toString()) {
                item(key = "streak_rescue_card") {
                    StreakRescueCard(
                        rescue = pendingRescue,
                        onWatchAd = { onWatchAdToRescueStreak(context.findActivity()) },
                        onDismiss = onDismissStreakRescue
                    )
                }
            }

            // Streak & Rank Hero Card
        item(key = "streak_hero") {
            StreakHeroCard(progress = progress, dayRecord = dayRecord, isToday = selectedDate == today)
        }

        // Primary CTA (Next uncleared stage OR Share)
        item(key = "primary_cta") {
            val nextUncleared = stages.firstOrNull { stage ->
                dayRecord?.stages?.get(stage.tier.stageIndex)?.completed != true
            }
            if (nextUncleared != null) {
                Button(
                    onClick = { onPlayStage(selectedDate, nextUncleared.tier.stageIndex) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.daily_continue_cta)} · ${nextUncleared.gridSize}×${nextUncleared.gridSize}",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            } else {
                OutlinedButton(
                    onClick = {
                        val share = buildDailyShareText(context, dateIso, dayRecord, progress)
                        shareText(context, share)
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.daily_share_cta))
                }
            }
        }

        // 4 Escalating Daily Stages (5x5 -> 8x8)
        items(stages, key = { "stage_${it.dateIso}_${it.tier.stageIndex}" }) { stageMeta ->
            val record = dayRecord?.stages?.get(stageMeta.tier.stageIndex)
            DailyStageCard(
                meta = stageMeta,
                record = record,
                onClick = { onPlayStage(selectedDate, stageMeta.tier.stageIndex) }
            )
        }

        // 14-day Recent Archive Strip
        item(key = "archive_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.daily_archive_title),
                    style = MaterialTheme.typography.titleMedium
                )
                if (selectedDate != today) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = "${stringResource(R.string.daily_backfill_badge)} · $dateIso",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        item(key = "archive_row") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(recentDates, key = { it.toString() }) { date ->
                    val rec = progress.dailyRecords[date.toString()]
                    ArchiveDateChip(
                        date = date,
                        isSelected = date == selectedDate,
                        record = rec,
                        onClick = { onSelectDate(date) }
                    )
                }
            }
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun StreakRescueCard(
    rescue: PendingStreakRescue,
    onWatchAd: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        border = BorderStroke(1.5.dp, StreakFlameEnd)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(StreakFlameStart, StreakFlameEnd))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.streak_rescue_title, rescue.brokenStreak),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = stringResource(R.string.streak_rescue_body, rescue.brokenStreak),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onWatchAd,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OndemandVideo,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.streak_rescue_cta), maxLines = 1)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.streak_rescue_dismiss))
                }
            }
        }
    }
}

@Composable
private fun StreakHeroCard(
    progress: UserProgress,
    dayRecord: DailyDayRecord?,
    isToday: Boolean
) {
    val currentRank = progress.rank
    val nextRank = LadderRank.nextRank(currentRank)
    val lpProgress = if (nextRank == null) 1f else {
        ((progress.ladderLp - currentRank.minLp).toFloat() / (nextRank.minLp - currentRank.minLp).toFloat())
            .coerceIn(0f, 1f)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Flame streak pill
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(StreakFlameStart, StreakFlameEnd))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${progress.currentStreak}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.daily_streak_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        Text(
                            text = "${stringResource(currentRank.titleRes())} · ${stringResource(R.string.ladder_lp_format, progress.ladderLp)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Best streak pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = CrownGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.daily_best_streak_pill, progress.bestStreak),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { lpProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cleared = dayRecord?.completedCount ?: 0
                Text(
                    text = if (dayRecord?.isFullClear == true) {
                        stringResource(R.string.daily_full_crown)
                    } else {
                        stringResource(R.string.daily_today_progress, cleared)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (dayRecord?.isFullClear == true) CrownGold else MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (nextRank != null) {
                    Text(
                        text = stringResource(
                            R.string.ladder_next_rank,
                            (nextRank.minLp - progress.ladderLp).coerceAtLeast(0),
                            stringResource(nextRank.titleRes())
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (isToday) {
                    Text(
                        text = stringResource(R.string.ladder_max_rank),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrownGold
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyStageCard(
    meta: DailyStageMeta,
    record: DailyStageRecord?,
    onClick: () -> Unit
) {
    val cleared = record?.completed == true
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (cleared) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (cleared) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Grid size emblem
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (cleared) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${meta.gridSize}×${meta.gridSize}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (cleared) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Stage ${meta.tier.stageIndex + 1} · ${stringResource(meta.tier.titleRes())}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (cleared) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!meta.hasArrows && meta.portalCount == 0 && !meta.isBlind) {
                            SmallFeaturePill(stringResource(R.string.mech_classic))
                        }
                        if (meta.hasArrows) {
                            SmallFeaturePill(stringResource(R.string.mech_arrows))
                        }
                        if (meta.portalCount > 0) {
                            SmallFeaturePill("${stringResource(R.string.mech_portals)} ×${meta.portalCount}")
                        }
                        if (meta.isBlind) {
                            SmallFeaturePill(stringResource(R.string.mech_blind))
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                if (record != null && record.completed) {
                    Text(
                        text = formatDuration(record.elapsedSeconds),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.daily_replay_stage),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.daily_play_stage),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallFeaturePill(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ArchiveDateChip(
    date: LocalDate,
    isSelected: Boolean,
    record: DailyDayRecord?,
    onClick: () -> Unit
) {
    val formatter = remember { DateTimeFormatter.ofPattern("MM/dd") }
    val isCrown = record?.isFullClear == true
    val hasPartial = (record?.completedCount ?: 0) > 0

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            isSelected -> MaterialTheme.colorScheme.primary
            isCrown -> CrownGold.copy(alpha = 0.16f)
            hasPartial -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(64.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = date.format(formatter),
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            when {
                isCrown -> Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else CrownGold,
                    modifier = Modifier.size(16.dp)
                )
                hasPartial -> Text(
                    text = "${record?.completedCount ?: 0}/4",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                )
                else -> Text(
                    text = "·",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
