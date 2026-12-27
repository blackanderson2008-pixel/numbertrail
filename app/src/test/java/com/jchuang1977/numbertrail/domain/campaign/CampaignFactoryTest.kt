package com.jchuang1977.numbertrail.domain.campaign

import com.jchuang1977.numbertrail.domain.engine.TrailEngine
import com.jchuang1977.numbertrail.domain.ladder.StreakLadderCalculator
import com.jchuang1977.numbertrail.domain.model.Cell
import com.jchuang1977.numbertrail.domain.model.UserProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignFactoryTest {

    @Test
    fun allFourSizesGenerateValidDeterministicCampaignLevelsAcrossAllChapters() {
        val sampleLevels = listOf(1, 10, 20, 21, 40, 41, 65, 66, 85, 86, 95, 100)
        for (size in CampaignFactory.SUPPORTED_SIZES) {
            for (level in sampleLevels) {
                val specA = CampaignFactory.generateLevel(size, level)
                val specB = CampaignFactory.generateLevel(size, level)
                assertEquals("Level $size-$level must be deterministic", specA, specB)
                assertEquals(size, specA.size)
                assertTrue("Level $size-$level must be solvable", TrailEngine.verifySolution(specA))
            }
        }
    }

    @Test
    fun campaignUnlockAndStarCalculationWorksPerSize() {
        var progress = UserProgress()
        // All 4 board sizes start with level 1 unlocked so player can pick any board size!
        for (size in CampaignFactory.SUPPORTED_SIZES) {
            assertEquals(1, progress.highestUnlockedCampaignLevel(size))
        }

        val reward = StreakLadderCalculator.recordCampaignLevelWin(
            progress = progress,
            gridSize = 7,
            level = 1,
            elapsedSeconds = 40,
            hintsUsed = 0,
            peeksUsed = 0
        )
        assertEquals(3, reward.campaignStars)
        progress = reward.updatedProgress
        assertEquals(2, progress.highestUnlockedCampaignLevel(7))
        assertEquals(1, progress.highestUnlockedCampaignLevel(5))
        assertEquals(3, progress.campaignStarsEarned(7))
    }

    @Test
    fun deadEndSplitDetectsStrandedUnreachableCells() {
        val spec = CampaignFactory.generateLevel(5, 1)
        // Build a horizontal divider across row 2 (or arbitrary barrier) using a synthetic 3x3 test
        val smallSpec = com.jchuang1977.numbertrail.domain.model.PuzzleSpec(
            id = "split_test",
            seed = 1L,
            size = 3,
            checkpoints = mapOf(Cell(0, 1) to 1, Cell(2, 2) to 2),
            numberCount = 2,
            walls = emptySet(),
            arrows = emptyMap(),
            portals = emptyList(),
            solution = listOf(
                Cell(0, 1), Cell(0, 0), Cell(1, 0), Cell(2, 0),
                Cell(2, 1), Cell(1, 1), Cell(0, 2), Cell(1, 2), Cell(2, 2)
            )
        )
        // Going straight down column 1 splits left column (col 0) and right column (col 2) into disconnected pockets!
        // When head is at (2,1) and we step to (2,0), all of col 2 becomes unreachable from (2,0)!
        val stranded = TrailEngine.detectUnreachableCells(
            spec = smallSpec,
            path = listOf(Cell(0, 1), Cell(1, 1), Cell(2, 1), Cell(2, 0))
        )
        assertTrue(Cell(0, 2) in stranded)
        assertTrue(Cell(1, 2) in stranded)
        assertTrue(Cell(2, 2) in stranded)
    }
}
