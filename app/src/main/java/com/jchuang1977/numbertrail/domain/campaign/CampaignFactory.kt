package com.jchuang1977.numbertrail.domain.campaign

import com.jchuang1977.numbertrail.domain.generator.GeneratorConfig
import com.jchuang1977.numbertrail.domain.generator.PuzzleGenerator
import com.jchuang1977.numbertrail.domain.model.BlindConfig
import com.jchuang1977.numbertrail.domain.model.PuzzleSpec

enum class CampaignChapter(
    val chapterIndex: Int,
    val startLevel: Int,
    val endLevel: Int
) {
    CLASSIC(1, 1, 20),
    ARROWS(2, 21, 40),
    PORTALS(3, 41, 65),
    COMBO(4, 66, 85),
    BLIND_MASTER(5, 86, 100);

    companion object {
        fun forLevel(level: Int): CampaignChapter {
            return entries.firstOrNull { level in it.startLevel..it.endLevel } ?: CLASSIC
        }
    }
}

data class CampaignLevelMeta(
    val gridSize: Int,
    val level: Int,
    val chapter: CampaignChapter,
    val hasArrows: Boolean,
    val portalCount: Int,
    val isBlind: Boolean,
    val parSeconds: Int
)

object CampaignFactory {

    val SUPPORTED_SIZES = listOf(5, 6, 7, 8)
    const val LEVELS_PER_SIZE = 100
    private const val CAMPAIGN_SALT = 0xC4A9_2026_7A1L

    fun levelMetasForSize(gridSize: Int): List<CampaignLevelMeta> {
        val size = gridSize.coerceIn(5, 8)
        return (1..LEVELS_PER_SIZE).map { level -> metaFor(size, level) }
    }

    fun metaFor(gridSize: Int, level: Int): CampaignLevelMeta {
        val size = gridSize.coerceIn(5, 8)
        val lv = level.coerceIn(1, LEVELS_PER_SIZE)
        val chapter = CampaignChapter.forLevel(lv)

        val hasArrows = when (chapter) {
            CampaignChapter.CLASSIC -> false
            CampaignChapter.ARROWS -> true
            CampaignChapter.PORTALS -> lv >= 55
            CampaignChapter.COMBO -> true
            CampaignChapter.BLIND_MASTER -> lv >= 91
        }
        val portalCount = when (chapter) {
            CampaignChapter.CLASSIC, CampaignChapter.ARROWS -> 0
            CampaignChapter.PORTALS -> if (size >= 7 && lv >= 56) 2 else 1
            CampaignChapter.COMBO -> if (size >= 7 && lv >= 76) 2 else 1
            CampaignChapter.BLIND_MASTER -> if (lv >= 96 && size >= 6) 1 else 0
        }
        val isBlind = chapter == CampaignChapter.BLIND_MASTER

        val basePar = when (size) {
            5 -> 35
            6 -> 65
            7 -> 105
            else -> 150
        }
        val extraPar = (if (hasArrows) 10 else 0) + (portalCount * 15) + (if (isBlind) 25 else 0)

        return CampaignLevelMeta(
            gridSize = size,
            level = lv,
            chapter = chapter,
            hasArrows = hasArrows,
            portalCount = portalCount,
            isBlind = isBlind,
            parSeconds = basePar + extraPar
        )
    }

    fun generateLevel(gridSize: Int, level: Int): PuzzleSpec {
        val meta = metaFor(gridSize, level)
        val size = meta.gridSize
        val lv = meta.level

        // Smooth difficulty ramp: gradually adjust checkpoints & walls within each chapter
        val chapterProgress = (lv - meta.chapter.startLevel).toFloat() /
            (meta.chapter.endLevel - meta.chapter.startLevel).coerceAtLeast(1).toFloat()

        val numberCount = when (size) {
            5 -> if (chapterProgress < 0.5f) 6 else 5
            6 -> if (chapterProgress < 0.5f) 8 else 7
            7 -> if (chapterProgress < 0.5f) 10 else 9
            else -> if (chapterProgress < 0.5f) 12 else 10
        }

        val wallCount = when (size) {
            5 -> 2 + (chapterProgress * 3).toInt()
            6 -> 4 + (chapterProgress * 4).toInt()
            7 -> 7 + (chapterProgress * 5).toInt()
            else -> 10 + (chapterProgress * 6).toInt()
        }

        val arrowCount = if (!meta.hasArrows) 0 else when (size) {
            5 -> 1 + (chapterProgress * 2).toInt()
            6 -> 2 + (chapterProgress * 2).toInt()
            7 -> 2 + (chapterProgress * 2).toInt()
            else -> 3 + (chapterProgress * 2).toInt()
        }

        val blindConfig = if (meta.isBlind) {
            val previewSec = when (size) {
                5 -> 6
                6 -> 8
                7 -> 10
                else -> 12
            }
            BlindConfig(previewSeconds = previewSec, maxPeeks = 2)
        } else null

        val config = GeneratorConfig(
            id = "campaign_${size}_${lv}",
            size = size,
            numberCount = numberCount,
            wallCount = wallCount,
            arrowCount = arrowCount,
            portalPairCount = meta.portalCount,
            blindConfig = blindConfig
        )
        return PuzzleGenerator.generate(config, deterministicSeed(size, lv))
    }

    fun computeStars(
        meta: CampaignLevelMeta,
        elapsedSeconds: Int,
        hintsUsed: Int,
        peeksUsed: Int
    ): Int {
        val blindClean = !meta.isBlind || peeksUsed == 0
        return when {
            hintsUsed == 0 && blindClean && elapsedSeconds <= meta.parSeconds -> 3
            hintsUsed <= 1 && (!meta.isBlind || peeksUsed <= 1) -> 2
            else -> 1
        }
    }

    fun deterministicSeed(gridSize: Int, level: Int): Long {
        var x = (gridSize.toLong() shl 24) xor (level.toLong() * 0x9E3779B97F4A7C15UL.toLong()) xor CAMPAIGN_SALT
        x = (x xor (x ushr 30)) * -4658895280553007687L
        x = (x xor (x ushr 27)) * -7723592293110705685L
        return x xor (x ushr 31)
    }
}
