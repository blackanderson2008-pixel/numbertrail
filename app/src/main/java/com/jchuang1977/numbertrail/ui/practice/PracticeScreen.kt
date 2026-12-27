package com.jchuang1977.numbertrail.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jchuang1977.numbertrail.R
import com.jchuang1977.numbertrail.domain.model.UserProgress
import com.jchuang1977.numbertrail.ui.common.formatDuration

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeScreen(
    progress: UserProgress,
    onStartPractice: (size: Int, arrows: Boolean, portals: Boolean, blind: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val sizes = listOf(5, 6, 7, 8)
    var selectedSize by rememberSaveable { mutableIntStateOf(5) }
    var withArrows by rememberSaveable { mutableStateOf(false) }
    var withPortals by rememberSaveable { mutableStateOf(false) }
    var withBlind by rememberSaveable { mutableStateOf(false) }

    // Ensure selectedSize stays unlocked
    if (!progress.isPracticeSizeUnlocked(selectedSize)) {
        selectedSize = 5
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = stringResource(R.string.practice_title),
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = stringResource(R.string.practice_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(sizes, key = { "grid_$it" }) { size ->
            val unlocked = progress.isPracticeSizeUnlocked(size)
            val (have, need) = progress.progressToUnlock(size)
            val solved = progress.solvedBySize[size] ?: 0
            val best = progress.bestTimeBySize[size]
            val selected = selectedSize == size

            Card(
                onClick = { if (unlocked) selectedSize = size },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        unlocked -> MaterialTheme.colorScheme.surface
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    }
                ),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (unlocked) {
                                        Text(
                                            text = "${size}×${size}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.surface
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = "${size}×${size} " + when (size) {
                                        5 -> stringResource(R.string.stage_warmup)
                                        6 -> stringResource(R.string.stage_flow)
                                        7 -> stringResource(R.string.stage_warp)
                                        else -> stringResource(R.string.stage_master)
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (unlocked) {
                                        val bestLabel = if (best != null) {
                                            stringResource(R.string.practice_best_time, formatDuration(best))
                                        } else {
                                            stringResource(R.string.practice_no_best)
                                        }
                                        "${stringResource(R.string.practice_solved_count, solved)} · $bestLabel"
                                    } else {
                                        stringResource(R.string.practice_locked_hint, (need - have).coerceAtLeast(1), size - 1)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (unlocked) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = stringResource(R.string.practice_unlocked_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (!unlocked) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { have.toFloat() / need.coerceAtLeast(1).toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }

        // Mechanics customization chips
        item(key = "mechanics_card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.practice_mechanics_header),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = withArrows,
                            onClick = { withArrows = !withArrows },
                            label = { Text(stringResource(R.string.mech_arrows)) },
                            leadingIcon = if (withArrows) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                        FilterChip(
                            selected = withPortals,
                            onClick = { withPortals = !withPortals },
                            label = { Text(stringResource(R.string.mech_portals)) },
                            leadingIcon = if (withPortals) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                        FilterChip(
                            selected = withBlind,
                            onClick = { withBlind = !withBlind },
                            label = { Text(stringResource(R.string.mech_blind)) },
                            leadingIcon = if (withBlind) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }
        }

        item(key = "start_cta") {
            Button(
                onClick = { onStartPractice(selectedSize, withArrows, withPortals, withBlind) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.practice_start_board, selectedSize),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}
