package com.jchuang1977.numbertrail.ui.campaign

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jchuang1977.numbertrail.R
import com.jchuang1977.numbertrail.domain.campaign.CampaignChapter
import com.jchuang1977.numbertrail.domain.campaign.CampaignFactory
import com.jchuang1977.numbertrail.domain.model.CampaignLevelRecord
import com.jchuang1977.numbertrail.domain.model.UserProgress
import com.jchuang1977.numbertrail.ui.theme.CrownGold
import kotlinx.coroutines.launch

@StringRes
private fun CampaignChapter.titleRes(): Int = when (this) {
    CampaignChapter.CLASSIC -> R.string.chapter_1_title
    CampaignChapter.ARROWS -> R.string.chapter_2_title
    CampaignChapter.PORTALS -> R.string.chapter_3_title
    CampaignChapter.COMBO -> R.string.chapter_4_title
    CampaignChapter.BLIND_MASTER -> R.string.chapter_5_title
}

@StringRes
private fun CampaignChapter.chipRes(): Int = when (this) {
    CampaignChapter.CLASSIC -> R.string.chapter_chip_1
    CampaignChapter.ARROWS -> R.string.chapter_chip_2
    CampaignChapter.PORTALS -> R.string.chapter_chip_3
    CampaignChapter.COMBO -> R.string.chapter_chip_4
    CampaignChapter.BLIND_MASTER -> R.string.chapter_chip_5
}

private data class MapRowChunk(
    val chapter: CampaignChapter,
    val rowIndexInChapter: Int,
    val levels: List<Int>,
    val reversed: Boolean
)

@Composable
fun CampaignMapScreen(
    progress: UserProgress,
    onPlayLevel: (gridSize: Int, level: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSize by rememberSaveable { mutableIntStateOf(5) }
    var filterOnlyUnder3Stars by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val highestUnlocked = progress.highestUnlockedCampaignLevel(selectedSize)
    val clearedCount = progress.campaignClearedCount(selectedSize)
    val earnedStars = progress.campaignStarsEarned(selectedSize)
    val totalStars = CampaignFactory.LEVELS_PER_SIZE * 3

    val underThreeStarLevels = remember(progress, selectedSize) {
        (1..CampaignFactory.LEVELS_PER_SIZE).filter { lv ->
            val stars = progress.campaignRecord(selectedSize, lv)?.stars ?: 0
            stars in 1..2
        }
    }

    // Build flat LazyColumn items with chapter headers and 5-node winding S-curve rows
    val chapterRows = remember {
        CampaignChapter.entries.associateWith { chapter ->
            val allLevels = (chapter.startLevel..chapter.endLevel).toList()
            allLevels.chunked(5).mapIndexed { idx, chunk ->
                MapRowChunk(
                    chapter = chapter,
                    rowIndexInChapter = idx,
                    levels = if (idx % 2 == 1) chunk.reversed() else chunk,
                    reversed = idx % 2 == 1
                )
            }
        }
    }

    val chapterStartIndices = remember(chapterRows) {
        val map = HashMap<CampaignChapter, Int>()
        var cursor = 4
        for (chapter in CampaignChapter.entries) {
            map[chapter] = cursor
            cursor += 1 + (chapterRows[chapter]?.size ?: 0)
        }
        map
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0: Header
        item(key = "header") {
            Column {
                Text(
                    text = stringResource(R.string.campaign_title),
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = stringResource(R.string.campaign_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1: 4 Board Size Selector (5x5 / 6x6 / 7x7 / 8x8)
        item(key = "size_selector") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CampaignFactory.SUPPORTED_SIZES.forEachIndexed { idx, size ->
                    SegmentedButton(
                        selected = selectedSize == size,
                        onClick = {
                            selectedSize = size
                            scope.launch { listState.scrollToItem(0) }
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = CampaignFactory.SUPPORTED_SIZES.size
                        )
                    ) {
                        Text("${size}×${size}")
                    }
                }
            }
        }

        // 2: Selected Board Summary + Frontier CTA + Quick Under-3-Star Jump
        item(key = "summary_card") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedSize}×${selectedSize} · ${stringResource(R.string.campaign_cleared_progress, clearedCount)}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = CrownGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.campaign_stars_progress, earnedStars, totalStars),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Button(
                            onClick = { onPlayLevel(selectedSize, highestUnlocked) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.campaign_continue_cta, highestUnlocked), maxLines = 1)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { clearedCount.toFloat() / CampaignFactory.LEVELS_PER_SIZE.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    if (underThreeStarLevels.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        val firstRetryLevel = underThreeStarLevels.first()
                        FilledTonalButton(
                            onClick = { onPlayLevel(selectedSize, firstRetryLevel) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.campaign_jump_under_3_stars, firstRetryLevel))
                        }
                    }
                }
            }
        }

        // 3: Quick Filter & Chapter Jump Chips
        item(key = "chapter_chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "filter_under_3") {
                    FilterChip(
                        selected = filterOnlyUnder3Stars,
                        onClick = { filterOnlyUnder3Stars = !filterOnlyUnder3Stars },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.StarHalf,
                                contentDescription = null,
                                tint = CrownGold,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.campaign_filter_under_3_stars, underThreeStarLevels.size))
                        }
                    )
                }

                if (!filterOnlyUnder3Stars) {
                    items(CampaignChapter.entries, key = { it.name }) { chapter ->
                        val currentFrontierChapter = CampaignChapter.forLevel(highestUnlocked)
                        FilterChip(
                            selected = chapter == currentFrontierChapter,
                            onClick = {
                                val targetIdx = chapterStartIndices[chapter] ?: 0
                                scope.launch { listState.animateScrollToItem(targetIdx) }
                            },
                            label = { Text(stringResource(chapter.chipRes())) }
                        )
                    }
                }
            }
        }

        // 4+: Either Filtered Under-3-Star Grid OR Full 5-Chapter S-Winding Map
        if (filterOnlyUnder3Stars) {
            if (underThreeStarLevels.isEmpty()) {
                item(key = "under_3_empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = CrownGold,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.campaign_under_3_stars_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                val filteredRows = underThreeStarLevels.chunked(5)
                items(
                    items = filteredRows,
                    key = { "under3_row_${selectedSize}_${it.first()}" }
                ) { levels ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        levels.forEach { level ->
                            LevelNodeItem(
                                level = level,
                                record = progress.campaignRecord(selectedSize, level),
                                unlocked = true,
                                isFrontier = false,
                                highlightNeedsThreeStars = true,
                                onClick = { onPlayLevel(selectedSize, level) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(5 - levels.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            CampaignChapter.entries.forEach { chapter ->
                val chapterLevels = chapter.startLevel..chapter.endLevel
                val chapterStars = chapterLevels.sumOf { lv ->
                    progress.campaignRecord(selectedSize, lv)?.stars ?: 0
                }
                val chapterMaxStars = chapterLevels.count() * 3
                val chapterUnder3Count = chapterLevels.count { lv ->
                    (progress.campaignRecord(selectedSize, lv)?.stars ?: 0) in 1..2
                }

                item(key = "chapter_header_${selectedSize}_${chapter.name}") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(chapter.titleRes()),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (chapterStars == chapterMaxStars) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CrownGold.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.campaign_chapter_all_3_stars),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrownGold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else if (chapterUnder3Count > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer
                                    ) {
                                        Text(
                                            text = stringResource(R.string.campaign_chapter_need_3_stars, chapterUnder3Count),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = CrownGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "$chapterStars/$chapterMaxStars",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                val rows = chapterRows[chapter].orEmpty()
                items(
                    items = rows,
                    key = { "row_${selectedSize}_${it.chapter.name}_${it.rowIndexInChapter}" }
                ) { rowChunk ->
                    WindingLevelRow(
                        levels = rowChunk.levels,
                        gridSize = selectedSize,
                        highestUnlocked = highestUnlocked,
                        progress = progress,
                        onPlayLevel = onPlayLevel
                    )
                }
            }
        }
    }
}

@Composable
private fun WindingLevelRow(
    levels: List<Int>,
    gridSize: Int,
    highestUnlocked: Int,
    progress: UserProgress,
    onPlayLevel: (Int, Int) -> Unit
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val activeLineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            if (levels.size >= 2) {
                val step = size.width / levels.size
                val y = size.height * 0.42f
                for (i in 0 until levels.size - 1) {
                    val x1 = step * (i + 0.5f)
                    val x2 = step * (i + 1.5f)
                    val lvA = levels[i]
                    val lvB = levels[i + 1]
                    val bothUnlocked = lvA <= highestUnlocked && lvB <= highestUnlocked
                    drawLine(
                        color = if (bothUnlocked) activeLineColor else lineColor,
                        start = Offset(x1, y),
                        end = Offset(x2, y),
                        strokeWidth = 8f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            levels.forEach { level ->
                val record = progress.campaignRecord(gridSize, level)
                val unlocked = level <= highestUnlocked
                val isFrontier = level == highestUnlocked
                val needsThreeStars = (record?.stars ?: 0) in 1..2
                LevelNodeItem(
                    level = level,
                    record = record,
                    unlocked = unlocked,
                    isFrontier = isFrontier,
                    highlightNeedsThreeStars = needsThreeStars,
                    onClick = { if (unlocked) onPlayLevel(gridSize, level) }
                )
            }
        }
    }
}

@Composable
private fun LevelNodeItem(
    level: Int,
    record: CampaignLevelRecord?,
    unlocked: Boolean,
    isFrontier: Boolean,
    highlightNeedsThreeStars: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cleared = (record?.stars ?: 0) > 0
    val stars = record?.stars ?: 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(62.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = unlocked, onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                cleared && stars == 3 -> MaterialTheme.colorScheme.primary
                cleared -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                isFrontier -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            },
            border = when {
                isFrontier -> BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
                highlightNeedsThreeStars -> BorderStroke(2.dp, CrownGold)
                cleared -> null
                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            },
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (unlocked) {
                    Text(
                        text = "$level",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            cleared -> MaterialTheme.colorScheme.onPrimary
                            isFrontier -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$level",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(3.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(14.dp)
        ) {
            if (cleared) {
                for (s in 1..3) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (s <= stars) CrownGold else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
            } else if (isFrontier) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}
