package com.jchuang1977.numbertrail.domain.generator

import com.jchuang1977.numbertrail.domain.daily.DailyChallengeFactory
import com.jchuang1977.numbertrail.domain.engine.TrailEngine
import com.jchuang1977.numbertrail.domain.model.BlindConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PuzzleGeneratorTest {

    @Test
    fun generates100SolvablePuzzlesAcrossAllSizesAndMechanics() {
        val configs = listOf(
            GeneratorConfig("c5", size = 5, numberCount = 5, wallCount = 3),
            GeneratorConfig("c6", size = 6, numberCount = 7, wallCount = 5, arrowCount = 3),
            GeneratorConfig("c7", size = 7, numberCount = 9, wallCount = 8, arrowCount = 2, portalPairCount = 1),
            GeneratorConfig("c8", size = 8, numberCount = 11, wallCount = 12, arrowCount = 3, portalPairCount = 2),
            GeneratorConfig(
                "c8_blind",
                size = 8,
                numberCount = 11,
                wallCount = 10,
                arrowCount = 2,
                portalPairCount = 0,
                blindConfig = BlindConfig(previewSeconds = 10, maxPeeks = 2)
            )
        )

        for (config in configs) {
            repeat(40) { i ->
                val seed = 1000L + i * 37L + config.size * 997L
                val startNs = System.nanoTime()
                val spec = PuzzleGenerator.generate(config, seed)
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000

                assertEquals(config.size * config.size, spec.solution.size)
                assertTrue("Solution must verify cleanly", TrailEngine.verifySolution(spec))
                assertTrue("Generation should be fast (<100ms), was ${elapsedMs}ms", elapsedMs < 100)

                // Portals must be non-adjacent and never overlap checkpoints
                for (portal in spec.portals) {
                    assertTrue(portal.first.manhattanTo(portal.second) >= 2)
                    assertEquals(null, spec.checkpointAt(portal.first))
                    assertEquals(null, spec.checkpointAt(portal.second))
                }
            }
        }
    }

    @Test
    fun dailyChallengeIsDeterministicAcrossRepeatedCalls() {
        val date = LocalDate.of(2026, 12, 27)
        for (stage in 0..3) {
            val a = DailyChallengeFactory.generateStage(date, stage)
            val b = DailyChallengeFactory.generateStage(date, stage)
            assertEquals(a, b)
            assertTrue(TrailEngine.verifySolution(a))
        }
    }

    @Test
    fun dailyChallengeCovers5x5To8x8WithProgressiveMechanics() {
        val evenDay = LocalDate.of(2026, 12, 26)
        val oddDay = LocalDate.of(2026, 12, 27)

        val stagesEven = (0..3).map { DailyChallengeFactory.generateStage(evenDay, it) }
        assertEquals(listOf(5, 6, 7, 8), stagesEven.map { it.size })
        assertTrue(stagesEven[1].hasArrows)
        assertTrue(stagesEven[2].hasPortals)

        val stagesOdd = (0..3).map { DailyChallengeFactory.generateStage(oddDay, it) }
        assertEquals(listOf(5, 6, 7, 8), stagesOdd.map { it.size })
        assertTrue(stagesEven[3].isBlindMode != stagesOdd[3].isBlindMode)
    }
}
