package com.jchuang1977.numbertrail.ui.play

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jchuang1977.numbertrail.R
import com.jchuang1977.numbertrail.domain.campaign.CampaignFactory
import com.jchuang1977.numbertrail.domain.model.Cell
import com.jchuang1977.numbertrail.domain.model.DailyStageTier
import com.jchuang1977.numbertrail.domain.model.GamePhase
import com.jchuang1977.numbertrail.domain.model.MoveRejectionReason
import com.jchuang1977.numbertrail.domain.model.UserProgress
import com.jchuang1977.numbertrail.ui.common.buildDailyShareText
import com.jchuang1977.numbertrail.ui.common.findActivity
import com.jchuang1977.numbertrail.ui.common.formatDuration
import com.jchuang1977.numbertrail.ui.common.shareText
import com.jchuang1977.numbertrail.ui.common.titleRes
import com.jchuang1977.numbertrail.ui.theme.CrownGold
import com.jchuang1977.numbertrail.ui.theme.StreakFlameStart
import kotlinx.coroutines.launch

@Composable
fun PlayScreen(
    viewModel: PlayViewModel,
    userProgress: UserProgress,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { event ->
            if (!uiState.settings.hapticsEnabled) return@collect
            when (event) {
                PlayFeedbackEvent.Step -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                is PlayFeedbackEvent.Checkpoint,
                PlayFeedbackEvent.PortalWarp,
                PlayFeedbackEvent.Victory,
                PlayFeedbackEvent.Reject -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    PlayContent(
        uiState = uiState,
        reduceMotion = reduceMotion,
        onBack = onBack,
        onGrab = viewModel::onGrab,
        onDragTo = viewModel::onDragTo,
        onUndo = viewModel::onUndo,
        onClear = viewModel::onClear,
        onHintClicked = viewModel::onHintClicked,
        onConfirmWatchHintAd = { viewModel.onConfirmWatchHintAd(context.findActivity()) },
        onDismissAdHintConfirm = viewModel::onDismissAdHintConfirmDialog,
        onConsumeSnackbar = viewModel::onConsumeSnackbar,
        onPeek = viewModel::onPeekBlind,
        onStartBlindNow = viewModel::onStartBlindNow,
        onNewBoard = viewModel::onNewPracticeBoard,
        onNextDailyStage = viewModel::onNextDailyStage,
        onNextCampaignLevel = viewModel::onNextCampaignLevel,
        onReplayCampaignLevel = viewModel::onReplayCampaignLevel,
        onRetry = { viewModel.loadPuzzle() },
        onToggleRules = viewModel::onToggleRulesDialog,
        onDismissWinSheet = viewModel::onDismissWinSheet,
        onReopenWinSheet = viewModel::onShowWinSheet,
        onShare = {
            val dateIso = uiState.args.dateIso
            val text = buildDailyShareText(
                context = context,
                dateIso = dateIso,
                dayRecord = userProgress.dailyRecords[dateIso],
                progress = userProgress
            )
            shareText(context, text)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayContent(
    uiState: PlayUiState,
    reduceMotion: Boolean,
    onBack: () -> Unit,
    onGrab: (Cell) -> Unit,
    onDragTo: (Cell) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onHintClicked: () -> Unit,
    onConfirmWatchHintAd: () -> Unit,
    onDismissAdHintConfirm: () -> Unit,
    onConsumeSnackbar: () -> Unit,
    onPeek: () -> Unit,
    onStartBlindNow: () -> Unit,
    onNewBoard: () -> Unit,
    onNextDailyStage: () -> Unit,
    onNextCampaignLevel: () -> Unit,
    onReplayCampaignLevel: () -> Unit,
    onRetry: () -> Unit,
    onToggleRules: (Boolean) -> Unit,
    onDismissWinSheet: () -> Unit,
    onReopenWinSheet: () -> Unit,
    onShare: () -> Unit
) {
    val trail = uiState.trailState
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarText = uiState.snackbarMessageRes?.let { stringResource(it) }

    LaunchedEffect(snackbarText) {
        if (snackbarText != null) {
            snackbarHostState.showSnackbar(snackbarText)
            onConsumeSnackbar()
        }
    }

    val showStranded = uiState.settings.deadEndAssistEnabled &&
        trail != null &&
        trail.phase == GamePhase.PLAYING &&
        trail.strandedWarningCells.isNotEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.play_back)
                        )
                    }
                },
                title = {
                    val titleText = when (uiState.args.mode) {
                        PlayMode.DAILY -> {
                            val tier = DailyStageTier.entries.getOrElse(uiState.args.stageIndex) { DailyStageTier.WARMUP_5 }
                            "${stringResource(tier.titleRes())} · ${tier.gridSize}×${tier.gridSize}"
                        }
                        PlayMode.CAMPAIGN -> {
                            stringResource(
                                R.string.campaign_level_title,
                                uiState.args.gridSize,
                                uiState.args.campaignLevel
                            )
                        }
                        PlayMode.PRACTICE -> {
                            "${uiState.args.gridSize}×${uiState.args.gridSize} ${stringResource(R.string.nav_practice)}"
                        }
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    val parSec = uiState.campaignParSeconds
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (parSec != null) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (uiState.isStillOnTrackForThreeStars) {
                                        CrownGold
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (parSec != null) {
                                    "${formatDuration(uiState.elapsedSeconds)} / ${formatDuration(parSec)}"
                                } else {
                                    formatDuration(uiState.elapsedSeconds)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { onToggleRules(true) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = stringResource(R.string.play_help)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            uiState.error != null || trail == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.error_load_failed),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onRetry) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Progress + active mechanics strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (trail.spec.hasArrows) {
                                MechanicTag(text = stringResource(R.string.mech_arrows))
                            }
                            if (trail.spec.hasPortals) {
                                MechanicTag(text = stringResource(R.string.mech_portals))
                            }
                            if (trail.spec.isBlindMode) {
                                MechanicTag(text = stringResource(R.string.mech_blind))
                            }
                            if (!trail.spec.hasArrows && !trail.spec.hasPortals && !trail.spec.isBlindMode) {
                                MechanicTag(text = stringResource(R.string.mech_classic))
                            }
                        }
                        Text(
                            text = stringResource(R.string.play_cells_progress, trail.filledCells, trail.totalCells),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { trail.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    // Fixed-height status/feedback banner (prevents layout jump!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            trail.phase == GamePhase.PREVIEW -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VisibilityOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.play_blind_preview_banner, uiState.blindPreviewRemaining),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        TextButton(
                                            onClick = onStartBlindNow,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text(stringResource(R.string.play_blind_start_now))
                                        }
                                    }
                                }
                            }

                            trail.lastRejection != MoveRejectionReason.NONE -> {
                                val msg = when (trail.lastRejection) {
                                    MoveRejectionReason.WALL_BLOCKED -> stringResource(R.string.reject_wall)
                                    MoveRejectionReason.WRONG_NUMBER_ORDER -> stringResource(
                                        R.string.reject_wrong_order,
                                        trail.expectedNextNumber ?: 1
                                    )
                                    MoveRejectionReason.FINAL_NUMBER_TOO_EARLY -> stringResource(
                                        R.string.reject_final_early,
                                        trail.spec.numberCount
                                    )
                                    MoveRejectionReason.ARROW_EXIT_LOCKED -> stringResource(R.string.reject_arrow_exit)
                                    MoveRejectionReason.ARROW_ENTRY_REVERSE -> stringResource(R.string.reject_arrow_reverse)
                                    else -> ""
                                }
                                if (msg.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            showStranded -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.play_stranded_warning),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }

                            uiState.isPeeking -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.play_blind_peeking_banner),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            uiState.isMaskingBlind -> {
                                Text(
                                    text = stringResource(R.string.play_blind_active_banner),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            else -> {
                                Text(
                                    text = stringResource(R.string.play_tip_default),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Main Interactive Board Canvas
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        BoardCanvas(
                            trailState = trail,
                            isMaskingBlind = uiState.isMaskingBlind,
                            showStrandedWarning = showStranded,
                            shakeTrigger = uiState.shakeTrigger,
                            reduceMotion = reduceMotion,
                            onGrab = onGrab,
                            onDragTo = onDragTo,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Reopen Win Sheet button if user dismissed it to inspect board
                    AnimatedVisibility(
                        visible = trail.phase == GamePhase.WON && !uiState.showWinSheet,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Button(
                            onClick = onReopenWinSheet,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .height(52.dp)
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.win_title))
                        }
                    }

                    // Thumb-zone Action Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThumbActionButton(
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            label = stringResource(R.string.play_undo),
                            enabled = trail.path.isNotEmpty() && trail.phase != GamePhase.PREVIEW,
                            onClick = onUndo,
                            modifier = Modifier.weight(1f)
                        )
                        ThumbActionButton(
                            icon = Icons.Rounded.DeleteOutline,
                            label = stringResource(R.string.play_clear),
                            enabled = trail.path.isNotEmpty(),
                            onClick = onClear,
                            modifier = Modifier.weight(1f)
                        )
                        ThumbActionButton(
                            icon = Icons.Rounded.OndemandVideo,
                            label = stringResource(R.string.play_hint_ad_label),
                            enabled = trail.phase == GamePhase.PLAYING && !uiState.isShowingAd,
                            onClick = onHintClicked,
                            modifier = Modifier.weight(1f)
                        )
                        when {
                            trail.spec.isBlindMode -> {
                                ThumbActionButton(
                                    icon = Icons.Rounded.Visibility,
                                    label = stringResource(R.string.play_peek, uiState.peeksRemaining),
                                    enabled = trail.phase == GamePhase.PLAYING && uiState.peeksRemaining > 0 && !uiState.isPeeking,
                                    onClick = onPeek,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            uiState.args.mode == PlayMode.PRACTICE -> {
                                ThumbActionButton(
                                    icon = Icons.Rounded.Refresh,
                                    label = stringResource(R.string.play_new_board),
                                    enabled = true,
                                    onClick = onNewBoard,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showAdHintConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissAdHintConfirm,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.OndemandVideo,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.ad_hint_confirm_title)) },
            text = { Text(stringResource(R.string.ad_hint_confirm_body)) },
            dismissButton = {
                TextButton(onClick = onDismissAdHintConfirm) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(onClick = onConfirmWatchHintAd) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.ad_watch_cta))
                }
            }
        )
    }

    if (uiState.showRulesDialog) {
        val initialSlide = when {
            trail?.spec?.isBlindMode == true -> 3
            trail?.spec?.hasPortals == true -> 2
            trail?.spec?.hasArrows == true -> 1
            else -> 0
        }
        RulesDialog(
            initialPage = initialSlide,
            onDismiss = { onToggleRules(false) }
        )
    }

    if (uiState.showWinSheet && trail != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissWinSheet,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            WinBottomSheetContent(
                uiState = uiState,
                onNextStage = onNextDailyStage,
                onNextCampaignLevel = onNextCampaignLevel,
                onReplayCampaignLevel = onReplayCampaignLevel,
                onNewBoard = onNewBoard,
                onShare = onShare,
                onSeeBoard = onDismissWinSheet,
                onBackToHub = onBack
            )
        }
    }
}

@Composable
private fun MechanicTag(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ThumbActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        modifier = modifier.height(56.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun WinBottomSheetContent(
    uiState: PlayUiState,
    onNextStage: () -> Unit,
    onNextCampaignLevel: () -> Unit,
    onReplayCampaignLevel: () -> Unit,
    onNewBoard: () -> Unit,
    onShare: () -> Unit,
    onSeeBoard: () -> Unit,
    onBackToHub: () -> Unit
) {
    val reward = uiState.reward
    val trail = uiState.trailState ?: return
    val isCrown = reward?.unlockedFullCrown == true
    val campaignStars = reward?.campaignStars ?: 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (uiState.args.mode == PlayMode.CAMPAIGN && campaignStars > 0) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (s in 1..3) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (s <= campaignStars) CrownGold else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(if (s == 2) 48.dp else 38.dp)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCrown) CrownGold.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCrown) Icons.Rounded.EmojiEvents else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (isCrown) CrownGold else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(if (isCrown) R.string.win_crown_title else R.string.win_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatBadgeCard(
                label = stringResource(R.string.win_time_label),
                value = formatDuration(uiState.elapsedSeconds),
                modifier = Modifier.weight(1f)
            )
            if (reward != null && reward.lpEarned > 0) {
                StatBadgeCard(
                    label = "LP",
                    value = stringResource(R.string.win_lp_gained, reward.lpEarned),
                    modifier = Modifier.weight(1f)
                )
            }
            if (reward != null && reward.updatedProgress.currentStreak > 0) {
                StatBadgeCard(
                    label = stringResource(R.string.daily_streak_label),
                    value = "${reward.updatedProgress.currentStreak}",
                    accent = StreakFlameStart,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (trail.hintsUsed == 0) {
                MechanicTag(stringResource(R.string.win_no_hint))
            }
            if (trail.spec.isBlindMode && trail.peeksUsed == 0) {
                MechanicTag(stringResource(R.string.win_pure_memory))
            }
        }

        // Explain why 3 stars wasn't reached in Campaign mode
        if (uiState.args.mode == PlayMode.CAMPAIGN && campaignStars in 1..2) {
            val parSec = uiState.campaignParSeconds
            val reasons = buildList {
                if (trail.hintsUsed > 0) add(stringResource(R.string.campaign_3_star_reason_hints))
                if (trail.spec.isBlindMode && trail.peeksUsed > 0) {
                    add(stringResource(R.string.campaign_3_star_reason_peeks))
                }
                if (parSec != null && uiState.elapsedSeconds > parSec) {
                    add(stringResource(R.string.campaign_3_star_reason_time, formatDuration(parSec)))
                }
            }
            if (reasons.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "${stringResource(R.string.campaign_3_star_missed_prefix)} ${reasons.joinToString(" · ")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        when {
            uiState.args.mode == PlayMode.DAILY && uiState.args.stageIndex < 3 -> {
                val nextSize = DailyStageTier.entries[uiState.args.stageIndex + 1].gridSize
                Button(
                    onClick = onNextStage,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.win_next_stage, nextSize))
                }
            }
            uiState.args.mode == PlayMode.CAMPAIGN -> {
                if (campaignStars in 1..2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onReplayCampaignLevel,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.campaign_replay_for_3_stars), maxLines = 1)
                        }
                        if (uiState.args.campaignLevel < CampaignFactory.LEVELS_PER_SIZE) {
                            Button(
                                onClick = onNextCampaignLevel,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.campaign_next_level, uiState.args.campaignLevel + 1), maxLines = 1)
                            }
                        }
                    }
                } else if (uiState.args.campaignLevel < CampaignFactory.LEVELS_PER_SIZE) {
                    Button(
                        onClick = onNextCampaignLevel,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.campaign_next_level, uiState.args.campaignLevel + 1))
                    }
                }
            }
            uiState.args.mode == PlayMode.PRACTICE -> {
                Button(
                    onClick = onNewBoard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.win_play_again))
                }
            }
            else -> {
                Button(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.win_share))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSeeBoard,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(stringResource(R.string.win_see_board))
            }
            OutlinedButton(
                onClick = onBackToHub,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(stringResource(R.string.win_done))
            }
        }
    }
}

@Composable
private fun StatBadgeCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent ?: MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class GuideSlide(
    @param:DrawableRes val imageRes: Int,
    @param:StringRes val titleRes: Int,
    @param:StringRes val bodyRes: Int
)

@Composable
fun RulesDialog(
    initialPage: Int = 0,
    onDismiss: () -> Unit
) {
    val slides = remember {
        listOf(
            GuideSlide(
                imageRes = R.drawable.guide_core_trail,
                titleRes = R.string.guide_slide_core_title,
                bodyRes = R.string.rules_core_body
            ),
            GuideSlide(
                imageRes = R.drawable.guide_one_way_arrow,
                titleRes = R.string.guide_slide_arrows_title,
                bodyRes = R.string.rules_arrows_body
            ),
            GuideSlide(
                imageRes = R.drawable.guide_portal_warp,
                titleRes = R.string.guide_slide_portals_title,
                bodyRes = R.string.rules_portals_body
            ),
            GuideSlide(
                imageRes = R.drawable.guide_timed_blind,
                titleRes = R.string.guide_slide_blind_title,
                bodyRes = R.string.rules_blind_body
            )
        )
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, slides.lastIndex),
        pageCount = { slides.size }
    )
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.rules_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val slide = slides[page]
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(id = slide.imageRes),
                            contentDescription = stringResource(slide.titleRes),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(slide.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(slide.bodyRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Page indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(slides.size) { index ->
                        val active = index == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(if (active) 22.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pagerState.currentPage > 0) {
                        TextButton(
                            onClick = {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            }
                        ) {
                            Text(stringResource(R.string.guide_prev))
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (pagerState.currentPage < slides.lastIndex) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                }
                            ) {
                                Text(stringResource(R.string.guide_next))
                            }
                        }
                        Button(onClick = onDismiss) {
                            Text(stringResource(R.string.rules_got_it))
                        }
                    }
                }
            }
        }
    }
}
