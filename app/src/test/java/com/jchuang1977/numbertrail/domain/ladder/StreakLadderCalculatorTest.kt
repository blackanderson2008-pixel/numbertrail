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
    fun streakShieldSavesOneMissedDayAndResetsWhenNoShield() {
        val day1 = LocalDate.of(2026, 12, 20)
        val day3 = LocalDate.of(2026, 12, 22) // missed Dec 21
        val initial = UserProgress(
            currentStreak = 5,
            bestStreak = 5,
            lastStreakDateIso = day1.toString(),
            streakShields = 1
        )

        val (saved, consumed) = StreakLadderCalculator.reconcileStreakOnLaunch(initial, day3)
        assertTrue(consumed)
        assertEquals(5, saved.currentStreak)
        assertEquals(0, saved.streakShields)

        // Missing another day with 0 shields resets streak
        val day5 = LocalDate.of(2026, 12, 24)
        val (reset, consumed2) = StreakLadderCalculator.reconcileStreakOnLaunch(saved, day5)
        assertFalse(consumed2)
        assertEquals(0, reset.currentStreak)
    }
}
