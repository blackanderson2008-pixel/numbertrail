package com.jchuang1977.numbertrail.domain.ladder

import com.jchuang1977.numbertrail.domain.model.LadderRank
import com.jchuang1977.numbertrail.domain.model.UserProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StreakLadderCalculatorTest {

    @Test
    fun dailyWinIncrementsStreakOncePerDayAndAwardsCrownOnAll4Stages() {
        val day1 = LocalDate.of(2026, 12, 26)
        var progress = UserProgress()

        val r1 = StreakLadderCalculator.recordDailyStageWin(
            progress = progress,
            challengeDate = day1,
            today = day1,
            stageIndex = 0,
            gridSize = 5,
            elapsedSeconds = 25,
            hintsUsed = 0,
            peeksUsed = 0,
            isBlind = false
        )
        assertTrue(r1.streakIncreased)
        assertFalse(r1.unlockedFullCrown)
        assertEquals(1, r1.updatedProgress.currentStreak)
        progress = r1.updatedProgress

        // Completing remaining stages on same day does not double-count streak, awards crown on 4th
        for (stage in 1..3) {
            val res = StreakLadderCalculator.recordDailyStageWin(
                progress = progress,
                challengeDate = day1,
                today = day1,
                stageIndex = stage,
                gridSize = 5 + stage,
                elapsedSeconds = 40,
                hintsUsed = 0,
                peeksUsed = 0,
                isBlind = stage == 3
            )
            assertFalse(res.streakIncreased)
            assertEquals(stage == 3, res.unlockedFullCrown)
            progress = res.updatedProgress
        }
        assertEquals(1, progress.currentStreak)
        assertTrue(progress.dailyRecords[day1.toString()]?.isFullClear == true)
        assertTrue(progress.ladderLp >= 500)
        assertEquals(LadderRank.SILVER_WALKER, progress.rank)
    }

    @Test
    fun consecutiveDayKeepsStreakAndMissedOneDayOffersRescue() {
        val day1 = LocalDate.of(2026, 12, 20)
        val day2 = LocalDate.of(2026, 12, 21)
        val day3 = LocalDate.of(2026, 12, 22) // missed Dec 21 (gap == 2)
        val day4 = LocalDate.of(2026, 12, 23) // missed 2 days (gap == 3)
        val initial = UserProgress(
            currentStreak = 9,
            bestStreak = 9,
            lastStreakDateIso = day1.toString()
        )

        val kept = StreakLadderCalculator.reconcileStreakOnLaunch(initial, day2)
        assertEquals(9, kept.currentStreak)
        assertEquals(null, kept.pendingStreakRescue)

        // Missing exactly 1 day creates a same-day rescue offer
        val broken = StreakLadderCalculator.reconcileStreakOnLaunch(initial, day3)
        assertEquals(0, broken.currentStreak)
        assertEquals(9, broken.pendingStreakRescue?.brokenStreak)
        assertEquals(day3.toString(), broken.pendingStreakRescue?.expiresOnDateIso)

        // Rescuing via ad restores streak = 9 and sets lastStreakDateIso = yesterday (day2)
        val rescued = StreakLadderCalculator.applyStreakRescue(broken, day3)
        assertEquals(9, rescued.currentStreak)
        assertEquals(day2.toString(), rescued.lastStreakDateIso)
        assertEquals(null, rescued.pendingStreakRescue)

        // Winning Stage 1 on day3 now cleanly advances streak to 10!
        val afterWin = StreakLadderCalculator.recordDailyStageWin(
            progress = rescued,
            challengeDate = day3,
            today = day3,
            stageIndex = 0,
            gridSize = 5,
            elapsedSeconds = 20,
            hintsUsed = 0,
            peeksUsed = 0,
            isBlind = false
        )
        assertEquals(10, afterWin.updatedProgress.currentStreak)
        assertEquals(10, afterWin.updatedProgress.bestStreak)

        // Letting rescue expire to next day clears pendingStreakRescue
        val expired = StreakLadderCalculator.reconcileStreakOnLaunch(broken, day4)
        assertEquals(0, expired.currentStreak)
        assertEquals(null, expired.pendingStreakRescue)
    }
}
