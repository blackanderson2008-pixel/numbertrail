package com.jchuang1977.numbertrail.domain.daily

import com.jchuang1977.numbertrail.domain.generator.GeneratorConfig
import com.jchuang1977.numbertrail.domain.generator.PuzzleGenerator
import com.jchuang1977.numbertrail.domain.model.BlindConfig
import com.jchuang1977.numbertrail.domain.model.DailyStageTier
import com.jchuang1977.numbertrail.domain.model.PuzzleSpec
import java.time.LocalDate

data class DailyStageMeta(
    val dateIso: String,
    val tier: DailyStageTier,
    val gridSize: Int,
    val hasArrows: Boolean,
    val portalCount: Int,
    val isBlind: Boolean,
    val seed: Long
)

object DailyChallengeFactory {

    private const val SALT = 0x5EED_7A1L

    fun stageMetasForDate(date: LocalDate): List<DailyStageMeta> {
        val dateIso = date.toString()
        val isBlindMasterDay = (date.dayOfYear % 2) == 1
        return listOf(
            DailyStageMeta(
                dateIso = dateIso,
                tier = DailyStageTier.WARMUP_5,
                gridSize = 5,
                hasArrows = false,
                portalCount = 0,
                isBlind = false,
                seed = deterministicSeed(date, 0)
            ),
            DailyStageMeta(
                dateIso = dateIso,
                tier = DailyStageTier.FLOW_6,
                gridSize = 6,
                hasArrows = true,
                portalCount = 0,
                isBlind = false,
                seed = deterministicSeed(date, 1)
            ),
            DailyStageMeta(
                dateIso = dateIso,
                tier = DailyStageTier.WARP_7,
                gridSize = 7,
                hasArrows = true,
                portalCount = 1,
                isBlind = false,
                seed = deterministicSeed(date, 2)
            ),
            DailyStageMeta(
                dateIso = dateIso,
                tier = DailyStageTier.MASTER_8,
                gridSize = 8,
                hasArrows = true,
                portalCount = if (isBlindMasterDay) 0 else 2,
                isBlind = isBlindMasterDay,
                seed = deterministicSeed(date, 3)
            )
        )
    }

    fun generateStage(date: LocalDate, stageIndex: Int): PuzzleSpec {
        val meta = stageMetasForDate(date)[stageIndex.coerceIn(0, 3)]
        val config = when (meta.tier) {
            DailyStageTier.WARMUP_5 -> GeneratorConfig(
                id = "daily_${meta.dateIso}_0",
                size = 5,
                numberCount = 5,
                wallCount = 3,
                arrowCount = 0,
                portalPairCount = 0
            )
            DailyStageTier.FLOW_6 -> GeneratorConfig(
                id = "daily_${meta.dateIso}_1",
                size = 6,
                numberCount = 7,
                wallCount = 5,
                arrowCount = 3,
                portalPairCount = 0
            )
            DailyStageTier.WARP_7 -> GeneratorConfig(
                id = "daily_${meta.dateIso}_2",
                size = 7,
                numberCount = 9,
                wallCount = 8,
                arrowCount = 2,
                portalPairCount = 1
            )
            DailyStageTier.MASTER_8 -> GeneratorConfig(
                id = "daily_${meta.dateIso}_3",
                size = 8,
                numberCount = 11,
                wallCount = if (meta.isBlind) 10 else 12,
                arrowCount = if (meta.isBlind) 2 else 3,
                portalPairCount = meta.portalCount,
                blindConfig = if (meta.isBlind) BlindConfig(previewSeconds = 11, maxPeeks = 2) else null
            )
        }
        return PuzzleGenerator.generate(config, meta.seed)
    }

    fun generatePractice(
        size: Int,
        withArrows: Boolean,
        withPortals: Boolean,
        withBlind: Boolean,
        seed: Long = System.nanoTime()
    ): PuzzleSpec {
        val clampedSize = size.coerceIn(5, 8)
        val numbers = when (clampedSize) {
            5 -> 5
            6 -> 7
            7 -> 9
            else -> 11
        }
        val walls = when (clampedSize) {
            5 -> 3
            6 -> 6
            7 -> 9
            else -> 12
        }
        val arrows = if (withArrows) when (clampedSize) {
            5 -> 2
            6 -> 3
            7 -> 3
            else -> 4
        } else 0
        val portals = if (withPortals) if (clampedSize >= 8) 2 else 1 else 0
        val blind = if (withBlind) {
            val sec = when (clampedSize) {
                5 -> 6
                6 -> 8
                7 -> 10
                else -> 12
            }
            BlindConfig(previewSeconds = sec, maxPeeks = 2)
        } else null

        val config = GeneratorConfig(
            id = "practice_${clampedSize}_${seed}",
            size = clampedSize,
            numberCount = numbers,
            wallCount = walls,
            arrowCount = arrows,
            portalPairCount = portals,
            blindConfig = blind
        )
        return PuzzleGenerator.generate(config, seed)
    }

    fun deterministicSeed(date: LocalDate, stageIndex: Int): Long {
        val dayKey = date.year.toLong() * 10000L + date.monthValue.toLong() * 100L + date.dayOfMonth.toLong()
        var x = (dayKey shl 8) xor (stageIndex.toLong() * 0x9E3779B97F4A7C15UL.toLong()) xor SALT
        // SplitMix64 avalanche for strong decorrelation across consecutive days and stages
        x = (x xor (x ushr 30)) * -4658895280553007687L
        x = (x xor (x ushr 27)) * -7723592293110705685L
        return x xor (x ushr 31)
    }
}
