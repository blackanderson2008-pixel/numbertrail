package com.jchuang1977.numbertrail.domain.ladder

import com.jchuang1977.numbertrail.domain.campaign.CampaignFactory
import com.jchuang1977.numbertrail.domain.model.CampaignLevelRecord
import com.jchuang1977.numbertrail.domain.model.DailyDayRecord
import com.jchuang1977.numbertrail.domain.model.DailyStageRecord
import com.jchuang1977.numbertrail.domain.model.DailyStageTier
import com.jchuang1977.numbertrail.domain.model.UserProgress
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class CompletionReward(
    val lpEarned: Int,
    val streakIncreased: Boolean,
    val shieldConsumed: Boolean,
    val shieldAwarded: Boolean,
    val unlockedFullCrown: Boolean,
    val campaignStars: Int = 0,
    val updatedProgress: UserProgress
)

object StreakLadderCalculator {

    /**
     * Checks streak continuity on app launch (consumes 1 shield if user missed exactly 1 day;
     * resets streak to 0 if gap > 2 days or no shield left).
     */
    fun reconcileStreakOnLaunch(progress: UserProgress, today: LocalDate): Pair<UserProgress, Boolean> {
        val lastIso = progress.lastStreakDateIso ?: return progress to false
        val lastDate = runCatching { LocalDate.parse(lastIso) }.getOrNull() ?: return progress to false
        val gap = ChronoUnit.DAYS.between(lastDate, today)

        return when {
            gap <= 1L -> progress to false
            gap == 2L && progress.streakShields > 0 && progress.currentStreak > 0 -> {
                val yesterdayIso = today.minusDays(1).toString()
                val updated = progress.copy(
                    streakShields = (progress.streakShields - 1).coerceAtLeast(0),
                    lastStreakDateIso = yesterdayIso,
                    lastShieldConsumedDateIso = yesterdayIso
                )
                updated to true
            }
            else -> {
                progress.copy(currentStreak = 0) to false
            }
        }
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
        val (reconciled, shieldConsumed) = reconcileStreakOnLaunch(progress, today)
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
        var newShields = reconciled.streakShields
        var streakIncreased = false
        var shieldAwarded = false

        if (isToday && reconciled.lastStreakDateIso != dateIso) {
            newStreak = reconciled.currentStreak + 1
            newBestStreak = maxOf(reconciled.bestStreak, newStreak)
            newLastDateIso = dateIso
            streakIncreased = true

            if (newStreak % 7 == 0 && newShields < UserProgress.MAX_STREAK_SHIELDS) {
                newShields++
                shieldAwarded = true
            }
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
            streakShields = newShields,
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
            shieldConsumed = shieldConsumed,
            shieldAwarded = shieldAwarded,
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
            shieldConsumed = false,
            shieldAwarded = false,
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
            shieldConsumed = false,
            shieldAwarded = false,
            unlockedFullCrown = false,
            campaignStars = stars,
            updatedProgress = updated
        )
    }
}
