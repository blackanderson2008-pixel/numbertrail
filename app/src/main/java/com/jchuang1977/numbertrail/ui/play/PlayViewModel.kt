package com.jchuang1977.numbertrail.ui.play

import android.app.Activity
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jchuang1977.numbertrail.R
import com.jchuang1977.numbertrail.data.ads.AdPlacement
import com.jchuang1977.numbertrail.data.ads.AdShowOutcome
import com.jchuang1977.numbertrail.data.ads.RewardedAdGateway
import com.jchuang1977.numbertrail.data.ads.RewardedAdLoadState
import com.jchuang1977.numbertrail.data.audio.SynthesizedSoundEngine
import com.jchuang1977.numbertrail.data.local.AppPreferencesStore
import com.jchuang1977.numbertrail.domain.campaign.CampaignFactory
import com.jchuang1977.numbertrail.domain.daily.DailyChallengeFactory
import com.jchuang1977.numbertrail.domain.engine.TrailEngine
import com.jchuang1977.numbertrail.domain.ladder.CompletionReward
import com.jchuang1977.numbertrail.domain.ladder.StreakLadderCalculator
import com.jchuang1977.numbertrail.domain.model.AppSettings
import com.jchuang1977.numbertrail.domain.model.Cell
import com.jchuang1977.numbertrail.domain.model.GamePhase
import com.jchuang1977.numbertrail.domain.model.MoveRejectionReason
import com.jchuang1977.numbertrail.domain.model.PuzzleSpec
import com.jchuang1977.numbertrail.domain.model.SavedGameSnapshot
import com.jchuang1977.numbertrail.domain.model.TrailState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class PlayMode {
    DAILY,
    CAMPAIGN,
    PRACTICE
}

data class PlayLaunchArgs(
    val mode: PlayMode,
    val dateIso: String = LocalDate.now().toString(),
    val stageIndex: Int = 0,
    val gridSize: Int = 5,
    val campaignLevel: Int = 1,
    val withArrows: Boolean = false,
    val withPortals: Boolean = false,
    val withBlind: Boolean = false
) {
    val modeKey: String
        get() = when (mode) {
            PlayMode.DAILY -> "daily_${dateIso}_${stageIndex}"
            PlayMode.CAMPAIGN -> "campaign_${gridSize}_${campaignLevel}"
            PlayMode.PRACTICE -> "practice_${gridSize}_${withArrows}_${withPortals}_${withBlind}"
        }
}

sealed interface PlayFeedbackEvent {
    data object Step : PlayFeedbackEvent
    data class Checkpoint(val number: Int) : PlayFeedbackEvent
    data object PortalWarp : PlayFeedbackEvent
    data object Reject : PlayFeedbackEvent
    data object Victory : PlayFeedbackEvent
}

data class PlayUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val args: PlayLaunchArgs = PlayLaunchArgs(PlayMode.DAILY),
    val trailState: TrailState? = null,
    val elapsedSeconds: Int = 0,
    val campaignParSeconds: Int? = null,
    val blindPreviewRemaining: Int = 0,
    val isPeeking: Boolean = false,
    val shakeTrigger: Int = 0,
    val showWinSheet: Boolean = false,
    val showRulesDialog: Boolean = false,
    val showAdHintConfirmDialog: Boolean = false,
    val isShowingAd: Boolean = false,
    val adLoadState: RewardedAdLoadState = RewardedAdLoadState.IDLE,
    @param:StringRes val snackbarMessageRes: Int? = null,
    val reward: CompletionReward? = null,
    val settings: AppSettings = AppSettings()
) {
    val isMaskingBlind: Boolean
        get() {
            val state = trailState ?: return false
            return state.spec.isBlindMode &&
                state.phase == GamePhase.PLAYING &&
                !isPeeking
        }

    val peeksRemaining: Int
        get() {
            val state = trailState ?: return 0
            val max = state.spec.blindConfig?.maxPeeks ?: 0
            return (max - state.peeksUsed).coerceAtLeast(0)
        }

    val isStillOnTrackForThreeStars: Boolean
        get() {
            val par = campaignParSeconds ?: return false
            val state = trailState ?: return false
            val blindClean = !state.spec.isBlindMode || state.peeksUsed == 0
            return state.hintsUsed == 0 && blindClean && elapsedSeconds <= par
        }
}

class PlayViewModel(
    private val initialArgs: PlayLaunchArgs,
    private val store: AppPreferencesStore,
    private val soundEngine: SynthesizedSoundEngine,
    private val rewardedAdGateway: RewardedAdGateway
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayUiState(args = initialArgs))
    val uiState: StateFlow<PlayUiState> = _uiState.asStateFlow()

    private val _feedback = MutableSharedFlow<PlayFeedbackEvent>(extraBufferCapacity = 16)
    val feedback: SharedFlow<PlayFeedbackEvent> = _feedback.asSharedFlow()

    private var timerJob: Job? = null
    private var previewJob: Job? = null
    private var peekJob: Job? = null
    private var hasRecordedWin = false

    init {
        viewModelScope.launch {
            store.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            rewardedAdGateway.loadState.collect { adState ->
                _uiState.update { it.copy(adLoadState = adState) }
            }
        }
        rewardedAdGateway.preload(AdPlacement.HINT)
        loadPuzzle(initialArgs, allowRestore = true)
    }

    fun loadPuzzle(args: PlayLaunchArgs = _uiState.value.args, allowRestore: Boolean = false) {
        timerJob?.cancel()
        previewJob?.cancel()
        peekJob?.cancel()
        hasRecordedWin = false

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    error = null,
                    args = args,
                    showWinSheet = false,
                    reward = null,
                    isPeeking = false
                )
            }
            try {
                val restored = if (allowRestore) store.loadGameSnapshot(args.modeKey) else null
                val spec: PuzzleSpec
                val initialPath: List<Cell>
                val initialElapsed: Int
                val initialHints: Int
                val initialPeeks: Int

                if (restored != null && restored.path.isNotEmpty()) {
                    spec = restored.spec
                    initialPath = restored.path
                    initialElapsed = restored.elapsedSeconds
                    initialHints = restored.hintsUsed
                    initialPeeks = restored.peeksUsed
                } else {
                    spec = withContext(Dispatchers.Default) {
                        when (args.mode) {
                            PlayMode.DAILY -> {
                                val date = runCatching { LocalDate.parse(args.dateIso) }.getOrDefault(LocalDate.now())
                                DailyChallengeFactory.generateStage(date, args.stageIndex)
                            }
                            PlayMode.CAMPAIGN -> {
                                CampaignFactory.generateLevel(args.gridSize, args.campaignLevel)
                            }
                            PlayMode.PRACTICE -> {
                                DailyChallengeFactory.generatePractice(
                                    size = args.gridSize,
                                    withArrows = args.withArrows,
                                    withPortals = args.withPortals,
                                    withBlind = args.withBlind
                                )
                            }
                        }
                    }
                    initialPath = emptyList()
                    initialElapsed = 0
                    initialHints = 0
                    initialPeeks = 0
                }

                val restoredInProgress = initialPath.isNotEmpty()
                val startPhase = if (spec.isBlindMode && !restoredInProgress) {
                    GamePhase.PREVIEW
                } else {
                    GamePhase.PLAYING
                }

                val trail = TrailState(
                    spec = spec,
                    path = initialPath,
                    phase = startPhase,
                    hintsUsed = initialHints,
                    peeksUsed = initialPeeks
                )

                val seenTutorials = store.progressFlow.first().seenTutorials
                val unseenMechanic = listOfNotNull(
                    "arrows".takeIf { spec.hasArrows && "arrows" !in seenTutorials },
                    "portals".takeIf { spec.hasPortals && "portals" !in seenTutorials },
                    "blind".takeIf { spec.isBlindMode && "blind" !in seenTutorials }
                ).firstOrNull()

                val parSeconds = if (args.mode == PlayMode.CAMPAIGN) {
                    CampaignFactory.metaFor(args.gridSize, args.campaignLevel).parSeconds
                } else null

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        trailState = trail,
                        elapsedSeconds = initialElapsed,
                        campaignParSeconds = parSeconds,
                        blindPreviewRemaining = if (startPhase == GamePhase.PREVIEW) {
                            spec.blindConfig?.previewSeconds ?: 0
                        } else 0,
                        showRulesDialog = unseenMechanic != null
                    )
                }

                if (unseenMechanic != null) {
                    store.updateProgress { prog ->
                        prog.copy(seenTutorials = prog.seenTutorials + unseenMechanic)
                    }
                }

                if (startPhase == GamePhase.PREVIEW) {
                    startBlindPreviewCountdown()
                } else {
                    startElapsedTimer()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Error") }
            }
        }
    }

    fun onGrab(cell: Cell) {
        val current = _uiState.value.trailState ?: return
        val next = TrailEngine.grab(current, cell)
        applyTransition(current, next)
    }

    fun onDragTo(cell: Cell) {
        val current = _uiState.value.trailState ?: return
        val next = TrailEngine.dragTo(current, cell)
        applyTransition(current, next)
    }

    fun onUndo() {
        val current = _uiState.value.trailState ?: return
        val next = TrailEngine.undo(current)
        if (next != current) {
            _uiState.update { it.copy(trailState = next) }
            persistSnapshot(next)
        }
    }

    fun onClear() {
        val current = _uiState.value.trailState ?: return
        val next = TrailEngine.clear(current)
        _uiState.update { it.copy(trailState = next) }
        persistSnapshot(next)
    }

    fun onHintClicked() {
        val current = _uiState.value.trailState ?: return
        if (current.phase != GamePhase.PLAYING) return
        if (_uiState.value.isShowingAd) return
        rewardedAdGateway.preload(AdPlacement.HINT)
        _uiState.update { it.copy(showAdHintConfirmDialog = true) }
    }

    fun onDismissAdHintConfirmDialog() {
        _uiState.update { it.copy(showAdHintConfirmDialog = false) }
    }

    fun onConfirmWatchHintAd(activity: Activity?) {
        val current = _uiState.value.trailState ?: return
        if (current.phase != GamePhase.PLAYING) return
        if (activity == null) {
            _uiState.update {
                it.copy(
                    showAdHintConfirmDialog = false,
                    snackbarMessageRes = R.string.ad_unavailable_msg
                )
            }
            return
        }

        _uiState.update { it.copy(showAdHintConfirmDialog = false, isShowingAd = true) }
        rewardedAdGateway.showRewardedAd(activity, AdPlacement.HINT) { outcome ->
            _uiState.update { it.copy(isShowingAd = false) }
            when (outcome) {
                is AdShowOutcome.Rewarded -> {
                    val latest = _uiState.value.trailState ?: return@showRewardedAd
                    if (latest.phase == GamePhase.PLAYING) {
                        val next = TrailEngine.applySmartHint(latest)
                        applyTransition(latest, next)
                    }
                }
                AdShowOutcome.DismissedWithoutReward -> {
                    _uiState.update { it.copy(snackbarMessageRes = R.string.ad_not_completed_msg) }
                }
                is AdShowOutcome.Unavailable -> {
                    _uiState.update { it.copy(snackbarMessageRes = R.string.ad_unavailable_msg) }
                }
            }
        }
    }

    fun onConsumeSnackbar() {
        _uiState.update { it.copy(snackbarMessageRes = null) }
    }

    fun onStartBlindNow() {
        val current = _uiState.value.trailState ?: return
        if (current.phase != GamePhase.PREVIEW) return
        previewJob?.cancel()
        val playing = TrailEngine.startFromPreview(current)
        _uiState.update {
            it.copy(
                trailState = playing,
                blindPreviewRemaining = 0
            )
        }
        startElapsedTimer()
    }

    fun onPeekBlind() {
        val state = _uiState.value
        val trail = state.trailState ?: return
        if (!trail.spec.isBlindMode || trail.phase != GamePhase.PLAYING) return
        if (state.isPeeking || state.peeksRemaining <= 0) return

        val updatedTrail = trail.copy(peeksUsed = trail.peeksUsed + 1)
        _uiState.update { it.copy(trailState = updatedTrail, isPeeking = true) }
        peekJob?.cancel()
        peekJob = viewModelScope.launch {
            delay(1500L)
            _uiState.update { it.copy(isPeeking = false) }
        }
    }

    fun onToggleRulesDialog(visible: Boolean) {
        _uiState.update { it.copy(showRulesDialog = visible) }
    }

    fun onDismissWinSheet() {
        _uiState.update { it.copy(showWinSheet = false) }
    }

    fun onShowWinSheet() {
        if (_uiState.value.trailState?.phase == GamePhase.WON) {
            _uiState.update { it.copy(showWinSheet = true) }
        }
    }

    fun onNextDailyStage() {
        val args = _uiState.value.args
        if (args.mode == PlayMode.DAILY && args.stageIndex < 3) {
            loadPuzzle(args.copy(stageIndex = args.stageIndex + 1), allowRestore = true)
        }
    }

    fun onNextCampaignLevel() {
        val args = _uiState.value.args
        if (args.mode == PlayMode.CAMPAIGN && args.campaignLevel < CampaignFactory.LEVELS_PER_SIZE) {
            loadPuzzle(args.copy(campaignLevel = args.campaignLevel + 1), allowRestore = true)
        }
    }

    fun onReplayCampaignLevel() {
        val args = _uiState.value.args
        if (args.mode == PlayMode.CAMPAIGN) {
            viewModelScope.launch { store.saveGameSnapshot(null) }
            loadPuzzle(args, allowRestore = false)
        }
    }

    fun onNewPracticeBoard() {
        val args = _uiState.value.args
        if (args.mode == PlayMode.PRACTICE) {
            loadPuzzle(args, allowRestore = false)
        }
    }

    private fun applyTransition(previous: TrailState, next: TrailState) {
        if (next == previous) return
        val soundOn = _uiState.value.settings.soundEnabled

        val rejected = next.lastRejection != MoveRejectionReason.NONE &&
            (next.lastRejection != previous.lastRejection || next.lastRejectedCell != previous.lastRejectedCell)

        _uiState.update {
            it.copy(
                trailState = next,
                shakeTrigger = if (rejected) it.shakeTrigger + 1 else it.shakeTrigger
            )
        }

        when {
            next.phase == GamePhase.WON && previous.phase != GamePhase.WON -> {
                timerJob?.cancel()
                soundEngine.playVictory(soundOn)
                _feedback.tryEmit(PlayFeedbackEvent.Victory)
                handleWin(next)
            }
            rejected -> {
                soundEngine.playReject(soundOn)
                _feedback.tryEmit(PlayFeedbackEvent.Reject)
            }
            next.path.size >= previous.path.size + 2 -> {
                // Portal warp or corner assist
                val last = next.path.last()
                val checkpoint = next.spec.checkpointAt(last)
                if (next.spec.portalAt(last) != null) {
                    soundEngine.playPortalWarp(soundOn)
                    _feedback.tryEmit(PlayFeedbackEvent.PortalWarp)
                } else if (checkpoint != null) {
                    soundEngine.playCheckpoint(checkpoint, soundOn)
                    _feedback.tryEmit(PlayFeedbackEvent.Checkpoint(checkpoint))
                } else {
                    soundEngine.playStep(soundOn)
                    _feedback.tryEmit(PlayFeedbackEvent.Step)
                }
            }
            next.path.size > previous.path.size -> {
                val last = next.path.last()
                val checkpoint = next.spec.checkpointAt(last)
                if (checkpoint != null) {
                    soundEngine.playCheckpoint(checkpoint, soundOn)
                    _feedback.tryEmit(PlayFeedbackEvent.Checkpoint(checkpoint))
                } else {
                    soundEngine.playStep(soundOn)
                    _feedback.tryEmit(PlayFeedbackEvent.Step)
                }
            }
        }

        if (next.phase == GamePhase.PLAYING) {
            persistSnapshot(next)
        }
    }

    private fun handleWin(wonState: TrailState) {
        if (hasRecordedWin) return
        hasRecordedWin = true
        val args = _uiState.value.args
        val elapsed = _uiState.value.elapsedSeconds

        viewModelScope.launch {
            store.saveGameSnapshot(null)
            var computedReward: CompletionReward? = null
            store.updateProgress { progress ->
                val reward = when (args.mode) {
                    PlayMode.DAILY -> {
                        val date = runCatching { LocalDate.parse(args.dateIso) }.getOrDefault(LocalDate.now())
                        StreakLadderCalculator.recordDailyStageWin(
                            progress = progress,
                            challengeDate = date,
                            today = LocalDate.now(),
                            stageIndex = args.stageIndex,
                            gridSize = wonState.spec.size,
                            elapsedSeconds = elapsed,
                            hintsUsed = wonState.hintsUsed,
                            peeksUsed = wonState.peeksUsed,
                            isBlind = wonState.spec.isBlindMode
                        )
                    }
                    PlayMode.CAMPAIGN -> {
                        StreakLadderCalculator.recordCampaignLevelWin(
                            progress = progress,
                            gridSize = args.gridSize,
                            level = args.campaignLevel,
                            elapsedSeconds = elapsed,
                            hintsUsed = wonState.hintsUsed,
                            peeksUsed = wonState.peeksUsed
                        )
                    }
                    PlayMode.PRACTICE -> {
                        StreakLadderCalculator.recordPracticeWin(
                            progress = progress,
                            gridSize = wonState.spec.size,
                            elapsedSeconds = elapsed,
                            hintsUsed = wonState.hintsUsed,
                            peeksUsed = wonState.peeksUsed,
                            isBlind = wonState.spec.isBlindMode
                        )
                    }
                }
                computedReward = reward
                reward.updatedProgress
            }
            delay(520L) // Let completion wave shimmer finish before raising sheet
            _uiState.update {
                it.copy(
                    reward = computedReward,
                    showWinSheet = true
                )
            }
        }
    }

    private fun startBlindPreviewCountdown() {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value
                if (state.showRulesDialog || state.showAdHintConfirmDialog || state.isShowingAd) continue
                val rem = state.blindPreviewRemaining - 1
                if (rem <= 0) {
                    onStartBlindNow()
                    break
                } else {
                    _uiState.update { it.copy(blindPreviewRemaining = rem) }
                }
            }
        }
    }

    private fun startElapsedTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value
                val paused = state.showRulesDialog || state.showAdHintConfirmDialog || state.isShowingAd
                if (state.trailState?.phase == GamePhase.PLAYING && !paused) {
                    _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
        }
    }

    private fun persistSnapshot(trail: TrailState) {
        val args = _uiState.value.args
        val elapsed = _uiState.value.elapsedSeconds
        viewModelScope.launch {
            val snapshot = if (trail.path.isEmpty() || trail.phase == GamePhase.WON) {
                null
            } else {
                SavedGameSnapshot(
                    spec = trail.spec,
                    path = trail.path,
                    elapsedSeconds = elapsed,
                    hintsUsed = trail.hintsUsed,
                    peeksUsed = trail.peeksUsed,
                    modeKey = args.modeKey
                )
            }
            store.saveGameSnapshot(snapshot)
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        previewJob?.cancel()
        peekJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val args: PlayLaunchArgs,
        private val store: AppPreferencesStore,
        private val soundEngine: SynthesizedSoundEngine,
        private val rewardedAdGateway: RewardedAdGateway
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayViewModel(args, store, soundEngine, rewardedAdGateway) as T
        }
    }
}
