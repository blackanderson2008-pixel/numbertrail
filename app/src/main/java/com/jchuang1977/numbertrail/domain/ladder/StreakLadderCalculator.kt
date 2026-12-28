package com.jchuang1977.numbertrail.domain.ladder

import com.jchuang1977.numbertrail.domain.campaign.CampaignFactory
import com.jchuang1977.numbertrail.domain.model.CampaignLevelRecord
import com.jchuang1977.numbertrail.domain.model.DailyDayRecord
import com.jchuang1977.numbertrail.domain.model.DailyStageRecord
import com.jchuang1977.numbertrail.domain.model.DailyStageTier
import com.jchuang1977.numbertrail.domain.model.PendingStreakRescue
import com.jchuang1977.numbertrail.domain.model.UserProgress
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class CompletionReward(
    val lpEarned: Int,
    val streakIncreased: Boolean,
    val unlockedFullCrown: Boolean,
    val campaignStars: Int = 0,
    val updatedProgress: UserProgress
)

object StreakLadderCalculator {

    /**
     * Checks streak continuity on app launch:
     * - Clears any expired pendingStreakRescue (valid only on its expiry date).
     * - gap <= 1 day: keeps streak intact.
     * - gap == 2 days & currentStreak > 0: resets currentStreak to 0 and creates a one-day
     *   PendingStreakRescue opportunity so the player can watch a rewarded ad to rescue it today.
     * - gap >= 3 days: resets currentStreak to 0 with no rescue available.
     */
    fun reconcileStreakOnLaunch(progress: UserProgress, today: LocalDate): UserProgress {
        val cleanedRescue = progress.pendingStreakRescue?.takeIf { pending ->
            val exp = runCatching { LocalDate.parse(pending.expiresOnDateIso) }.getOrNull()
            exp != null && !today.isAfter(exp)
        }
        val base = if (cleanedRescue != progress.pendingStreakRescue) {
            progress.copy(pendingStreakRescue = cleanedRescue)
        } else {
            progress
        }

        val lastIso = base.lastStreakDateIso ?: return base
        val lastDate = runCatching { LocalDate.parse(lastIso) }.getOrNull() ?: return base
        val gap = ChronoUnit.DAYS.between(lastDate, today)

        return when {
            gap <= 1L -> base
            gap == 2L && base.currentStreak > 0 -> base.copy(
                currentStreak = 0,
                pendingStreakRescue = PendingStreakRescue(
                    brokenStreak = base.currentStreak,
                    expiresOnDateIso = today.toString()
                )
            )
            else -> base.copy(
                currentStreak = 0,
                pendingStreakRescue = if (gap >= 3L) null else base.pendingStreakRescue
            )
        }
    }

    fun applyStreakRescue(progress: UserProgress, today: LocalDate): UserProgress {
        val pending = progress.pendingStreakRescue ?: return progress
        if (pending.expiresOnDateIso != today.toString() || pending.brokenStreak <= 0) {
            return progress.copy(pendingStreakRescue = null)
        }
        return progress.copy(
            currentStreak = pending.brokenStreak,
            bestStreak = maxOf(progress.bestStreak, pending.brokenStreak),
            lastStreakDateIso = today.minusDays(1).toString(),
            pendingStreakRescue = null
        )
    }

    fun dismissStreakRescue(progress: UserProgress): UserProgress {
        return progress.copy(pendingStreakRescue = null)
    }

    fun recordDailyStageWin(
        progress: UserProgress,
        challengeDate: LocalDate,
        today: LocalDate,
        stageIndex: Int,
        gridSize: Int,
        elapsedSeconds: Int,
        hintsUsed: Int,
        peeksUsed: Int,
        isBlind: Boolean
    ): CompletionReward {
        val reconciled = reconcileStreakOnLaunch(progress, today)
        val dateIso = challengeDate.toString()
        val isToday = challengeDate == today

        val existingDay = reconciled.dailyRecords[dateIso] ?: DailyDayRecord(
            dateIso = dateIso,
            isBackfill = !isToday
        )
        val alreadyClearedStage = existingDay.stages[stageIndex]?.completed == true
        val wasAlreadyFullClear = existingDay.isFullClear

        val newStageRecord = DailyStageRecord(
            stageIndex = stageIndex,
            completed = true,
            elapsedSeconds = elapsedSeconds,
            hintsUsed = hintsUsed,
            peeksUsed = peeksUsed,
            isBlind = isBlind
        )
        val updatedDay = existingDay.copy(
            stages = existingDay.stages + (stageIndex to newStageRecord)
        )

        val tier = DailyStageTier.entries.getOrElse(stageIndex) { DailyStageTier.WARMUP_5 }
        val isPerfect = hintsUsed == 0 && (!isBlind || peeksUsed == 0)

        var lpEarned = 0
        if (!alreadyClearedStage) {
            lpEarned += tier.baseLp
            if (hintsUsed == 0) lpEarned += 20
            if (isBlind && peeksUsed == 0) lpEarned += 35
            if (!isToday) lpEarned = (lpEarned * 0.6).toInt()
        }

        val unlockedFullCrown = !wasAlreadyFullClear && updatedDay.isFullClear
        if (unlockedFullCrown) {
            lpEarned += if (isToday) 150 else 60
        }

        // Streak update (only for today's challenge)
        var newStreak = reconciled.currentStreak
        var newBestStreak = reconciled.bestStreak
        var newLastDateIso = reconciled.lastStreakDateIso
        var streakIncreased = false

        if (isToday && reconciled.lastStreakDateIso != dateIso) {
            newStreak = reconciled.currentStreak + 1
            newBestStreak = maxOf(reconciled.bestStreak, newStreak)
            newLastDateIso = dateIso
            streakIncreased = true
        }

        val newSolvedBySize = reconciled.solvedBySize.toMutableMap()
        if (!alreadyClearedStage) {
            newSolvedBySize[gridSize] = (newSolvedBySize[gridSize] ?: 0) + 1
        }

        val newBestTimeBySize = reconciled.bestTimeBySize.toMutableMap()
        val prevBest = newBestTimeBySize[gridSize]
        if (elapsedSeconds > 0 && (prevBest == null || elapsedSeconds < prevBest)) {
            newBestTimeBySize[gridSize] = elapsedSeconds
        }

        val updatedProgress = reconciled.copy(
            currentStreak = newStreak,
            bestStreak = newBestStreak,
            lastStreakDateIso = newLastDateIso,
            pendingStreakRescue = if (isToday) null else reconciled.pendingStreakRescue,
            ladderLp = reconciled.ladderLp + lpEarned,
            totalSolved = reconciled.totalSolved + if (alreadyClearedStage) 0 else 1,
            perfectSolved = reconciled.perfectSolved + if (!alreadyClearedStage && isPerfect) 1 else 0,
            solvedBySize = newSolvedBySize,
            bestTimeBySize = newBestTimeBySize,
            dailyRecords = reconciled.dailyRecords + (dateIso to updatedDay)
        )

        return CompletionReward(
            lpEarned = lpEarned,
            streakIncreased = streakIncreased,
            unlockedFullCrown = unlockedFullCrown,
            updatedProgress = updatedProgress
        )
    }

    fun recordPracticeWin(
        progress: UserProgress,
        gridSize: Int,
        elapsedSeconds: Int,
        hintsUsed: Int,
        peeksUsed: Int,
        isBlind: Boolean
    ): CompletionReward {
        val isPerfect = hintsUsed == 0 && (!isBlind || peeksUsed == 0)
        val baseLp = when (gridSize) {
            5 -> 20
            6 -> 35
            7 -> 55
            else -> 80
        }
        val lpEarned = baseLp + (if (hintsUsed == 0) 10 else 0) + (if (isBlind && peeksUsed == 0) 20 else 0)

        val newSolvedBySize = progress.solvedBySize.toMutableMap()
        newSolvedBySize[gridSize] = (newSolvedBySize[gridSize] ?: 0) + 1

        val newBestTimeBySize = progress.bestTimeBySize.toMutableMap()
        val prevBest = newBestTimeBySize[gridSize]
        if (elapsedSeconds > 0 && (prevBest == null || elapsedSeconds < prevBest)) {
            newBestTimeBySize[gridSize] = elapsedSeconds
        }

        val updated = progress.copy(
            ladderLp = progress.ladderLp + lpEarned,
            totalSolved = progress.totalSolved + 1,
            perfectSolved = progress.perfectSolved + if (isPerfect) 1 else 0,
            solvedBySize = newSolvedBySize,
            bestTimeBySize = newBestTimeBySize
        )

        return CompletionReward(
            lpEarned = lpEarned,
            streakIncreased = false,
            unlockedFullCrown = false,
            updatedProgress = updated
        )
    }

    fun recordCampaignLevelWin(
        progress: UserProgress,
        gridSize: Int,
        level: Int,
        elapsedSeconds: Int,
        hintsUsed: Int,
        peeksUsed: Int
    ): CompletionReward {
        val meta = CampaignFactory.metaFor(gridSize, level)
        val stars = CampaignFactory.computeStars(meta, elapsedSeconds, hintsUsed, peeksUsed)
        val key = progress.campaignKey(gridSize, level)
        val prev = progress.campaignRecords[key]
        val isFirstClear = prev == null || prev.stars == 0

        val bestStars = maxOf(prev?.stars ?: 0, stars)
        val bestSec = if (prev != null && prev.bestSeconds > 0) {
            minOf(prev.bestSeconds, elapsedSeconds.coerceAtLeast(1))
        } else {
            elapsedSeconds.coerceAtLeast(1)
        }

        val updatedRecord = CampaignLevelRecord(
            gridSize = gridSize,
            level = level,
            stars = bestStars,
            bestSeconds = bestSec
        )

        val baseLp = when (gridSize) {
            5 -> 25
            6 -> 40
            7 -> 60
            else -> 90
        }
        val lpEarned = when {
            isFirstClear -> baseLp + (stars * 10)
            stars > prev.stars -> (stars - prev.stars) * 15
            else -> 5
        }

        val isPerfect = hintsUsed == 0 && (!meta.isBlind || peeksUsed == 0)
        val newSolvedBySize = progress.solvedBySize.toMutableMap()
        if (isFirstClear) {
            newSolvedBySize[gridSize] = (newSolvedBySize[gridSize] ?: 0) + 1
        }
        val newBestTimeBySize = progress.bestTimeBySize.toMutableMap()
        val prevGlobalBest = newBestTimeBySize[gridSize]
        if (elapsedSeconds > 0 && (prevGlobalBest == null || elapsedSeconds < prevGlobalBest)) {
            newBestTimeBySize[gridSize] = elapsedSeconds
        }

        val updated = progress.copy(
            ladderLp = progress.ladderLp + lpEarned,
            totalSolved = progress.totalSolved + if (isFirstClear) 1 else 0,
            perfectSolved = progress.perfectSolved + if (isFirstClear && isPerfect) 1 else 0,
            solvedBySize = newSolvedBySize,
            bestTimeBySize = newBestTimeBySize,
            campaignRecords = progress.campaignRecords + (key to updatedRecord)
        )

        return CompletionReward(
            lpEarned = lpEarned,
            streakIncreased = false,
            unlockedFullCrown = false,
            campaignStars = stars,
            updatedProgress = updated
        )
    }
}
