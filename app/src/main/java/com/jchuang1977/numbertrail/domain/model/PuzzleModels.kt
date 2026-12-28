package com.jchuang1977.numbertrail.domain.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
data class Cell(val row: Int, val col: Int) {
    fun manhattanTo(other: Cell): Int = abs(row - other.row) + abs(col - other.col)

    fun isOrthogonalTo(other: Cell): Boolean = manhattanTo(other) == 1

    fun directionTo(other: Cell): Direction? = when {
        other.row == row - 1 && other.col == col -> Direction.UP
        other.row == row + 1 && other.col == col -> Direction.DOWN
        other.row == row && other.col == col - 1 -> Direction.LEFT
        other.row == row && other.col == col + 1 -> Direction.RIGHT
        else -> null
    }

    fun step(direction: Direction): Cell = Cell(row + direction.dRow, col + direction.dCol)
}

@Serializable
enum class Direction(val dRow: Int, val dCol: Int) {
    UP(-1, 0),
    DOWN(1, 0),
    LEFT(0, -1),
    RIGHT(0, 1);

    fun opposite(): Direction = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
    }
}

@Serializable
data class WallEdge(val a: Cell, val b: Cell) {
    companion object {
        fun of(first: Cell, second: Cell): WallEdge {
            return if (first.row < second.row || (first.row == second.row && first.col <= second.col)) {
                WallEdge(first, second)
            } else {
                WallEdge(second, first)
            }
        }
    }
}

@Serializable
data class PortalPair(
    val id: Int,
    val first: Cell,
    val second: Cell
) {
    fun contains(cell: Cell): Boolean = cell == first || cell == second

    fun partnerOf(cell: Cell): Cell? = when (cell) {
        first -> second
        second -> first
        else -> null
    }

    val label: String
        get() = when (id) {
            0 -> "A"
            1 -> "B"
            else -> ('A' + id).toString()
        }
}

@Serializable
data class BlindConfig(
    val previewSeconds: Int,
    val maxPeeks: Int = 2
)

@Serializable
data class PuzzleSpec(
    val id: String,
    val seed: Long,
    val size: Int,
    val checkpoints: Map<Cell, Int>,
    val numberCount: Int,
    val walls: Set<WallEdge>,
    val arrows: Map<Cell, Direction>,
    val portals: List<PortalPair>,
    val blindConfig: BlindConfig? = null,
    val solution: List<Cell>
) {
    val totalCells: Int get() = size * size

    val startCell: Cell
        get() = checkpoints.entries.first { it.value == 1 }.key

    val endCell: Cell
        get() = checkpoints.entries.first { it.value == numberCount }.key

    val hasArrows: Boolean get() = arrows.isNotEmpty()
    val hasPortals: Boolean get() = portals.isNotEmpty()
    val isBlindMode: Boolean get() = blindConfig != null

    fun checkpointAt(cell: Cell): Int? = checkpoints[cell]

    fun arrowAt(cell: Cell): Direction? = arrows[cell]

    fun portalAt(cell: Cell): PortalPair? = portals.firstOrNull { it.contains(cell) }

    fun isWallBetween(a: Cell, b: Cell): Boolean = WallEdge.of(a, b) in walls
}

enum class GamePhase {
    PREVIEW,
    PLAYING,
    WON
}

enum class MoveRejectionReason {
    NONE,
    WALL_BLOCKED,
    WRONG_NUMBER_ORDER,
    FINAL_NUMBER_TOO_EARLY,
    ARROW_EXIT_LOCKED,
    ARROW_ENTRY_REVERSE,
    NOT_ADJACENT
}

data class TrailState(
    val spec: PuzzleSpec,
    val path: List<Cell> = emptyList(),
    val phase: GamePhase = if (spec.isBlindMode) GamePhase.PREVIEW else GamePhase.PLAYING,
    val hintsUsed: Int = 0,
    val peeksUsed: Int = 0,
    val hintHighlightCells: Set<Cell> = emptySet(),
    val strandedWarningCells: Set<Cell> = emptySet(),
    val lastRejection: MoveRejectionReason = MoveRejectionReason.NONE,
    val lastRejectedCell: Cell? = null,
    val expectedNextNumber: Int? = null
) {
    val filledCells: Int get() = path.size
    val totalCells: Int get() = spec.totalCells
    val progressFraction: Float get() = if (totalCells == 0) 0f else filledCells.toFloat() / totalCells.toFloat()

    val highestCheckpointVisited: Int
        get() {
            var max = 0
            for (cell in path) {
                val n = spec.checkpointAt(cell)
                if (n != null && n > max) max = n
            }
            return max
        }
}

@Serializable
enum class DailyStageTier(
    val stageIndex: Int,
    val gridSize: Int,
    val baseLp: Int
) {
    WARMUP_5(0, 5, 40),
    FLOW_6(1, 6, 70),
    WARP_7(2, 7, 110),
    MASTER_8(3, 8, 160)
}

@Serializable
enum class BoardThemeId {
    DEFAULT,
    BLUEPRINT,
    TERRACOTTA,
    AURORA
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
enum class AppLanguage {
    SYSTEM,
    ZH_TW,
    EN
}

enum class LadderRank(
    val level: Int,
    val minLp: Int,
    val unlockedTheme: BoardThemeId? = null
) {
    BRONZE_APPRENTICE(1, 0, BoardThemeId.DEFAULT),
    SILVER_WALKER(2, 300, BoardThemeId.BLUEPRINT),
    JADE_ARCHITECT(3, 800, null),
    AMBER_NAVIGATOR(4, 1600, BoardThemeId.TERRACOTTA),
    CELESTIAL_MASTER(5, 3000, BoardThemeId.AURORA),
    ENDLESS_LEGEND(6, 5000, null);

    companion object {
        fun fromLp(lp: Int): LadderRank {
            return entries.lastOrNull { lp >= it.minLp } ?: BRONZE_APPRENTICE
        }

        fun nextRank(current: LadderRank): LadderRank? {
            return entries.firstOrNull { it.level == current.level + 1 }
        }
    }
}

@Serializable
data class DailyStageRecord(
    val stageIndex: Int,
    val completed: Boolean = false,
    val elapsedSeconds: Int = 0,
    val hintsUsed: Int = 0,
    val peeksUsed: Int = 0,
    val isBlind: Boolean = false
)

@Serializable
data class DailyDayRecord(
    val dateIso: String,
    val stages: Map<Int, DailyStageRecord> = emptyMap(),
    val isBackfill: Boolean = false
) {
    val completedCount: Int get() = stages.values.count { it.completed }
    val hasKeptStreak: Boolean get() = stages[0]?.completed == true || completedCount > 0
    val isFullClear: Boolean get() = completedCount >= DailyStageTier.entries.size
    val totalElapsedSeconds: Int get() = stages.values.filter { it.completed }.sumOf { it.elapsedSeconds }
}

@Serializable
data class CampaignLevelRecord(
    val gridSize: Int,
    val level: Int,
    val stars: Int = 0, // 1..3
    val bestSeconds: Int = 0
)

@Serializable
data class PendingStreakRescue(
    val brokenStreak: Int,
    val expiresOnDateIso: String
)

@Serializable
data class UserProgress(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastStreakDateIso: String? = null,
    val pendingStreakRescue: PendingStreakRescue? = null,
    val ladderLp: Int = 0,
    val totalSolved: Int = 0,
    val perfectSolved: Int = 0,
    val solvedBySize: Map<Int, Int> = emptyMap(),
    val bestTimeBySize: Map<Int, Int> = emptyMap(),
    val dailyRecords: Map<String, DailyDayRecord> = emptyMap(),
    val campaignRecords: Map<String, CampaignLevelRecord> = emptyMap(),
    val seenTutorials: Set<String> = emptySet()
) {
    val rank: LadderRank get() = LadderRank.fromLp(ladderLp)

    fun campaignKey(gridSize: Int, level: Int): String = "${gridSize}_${level}"

    fun campaignRecord(gridSize: Int, level: Int): CampaignLevelRecord? =
        campaignRecords[campaignKey(gridSize, level)]

    fun highestUnlockedCampaignLevel(gridSize: Int): Int {
        var maxCleared = 0
        for (rec in campaignRecords.values) {
            if (rec.gridSize == gridSize && rec.stars > 0 && rec.level > maxCleared) {
                maxCleared = rec.level
            }
        }
        return (maxCleared + 1).coerceAtMost(CAMPAIGN_LEVELS_PER_SIZE)
    }

    fun campaignStarsEarned(gridSize: Int): Int =
        campaignRecords.values.filter { it.gridSize == gridSize }.sumOf { it.stars }

    fun campaignClearedCount(gridSize: Int): Int =
        campaignRecords.values.count { it.gridSize == gridSize && it.stars > 0 }

    val unlockedThemes: Set<BoardThemeId>
        get() = buildSet {
            add(BoardThemeId.DEFAULT)
            LadderRank.entries.forEach { tier ->
                if (ladderLp >= tier.minLp && tier.unlockedTheme != null) {
                    add(tier.unlockedTheme)
                }
            }
        }

    fun isPracticeSizeUnlocked(size: Int): Boolean = when (size) {
        5 -> true
        6 -> (solvedBySize[5] ?: 0) >= UNLOCK_6_REQUIRED
        7 -> (solvedBySize[6] ?: 0) >= UNLOCK_7_REQUIRED
        8 -> (solvedBySize[7] ?: 0) >= UNLOCK_8_REQUIRED
        else -> false
    }

    fun progressToUnlock(size: Int): Pair<Int, Int> = when (size) {
        5 -> 1 to 1
        6 -> (solvedBySize[5] ?: 0).coerceAtMost(UNLOCK_6_REQUIRED) to UNLOCK_6_REQUIRED
        7 -> (solvedBySize[6] ?: 0).coerceAtMost(UNLOCK_7_REQUIRED) to UNLOCK_7_REQUIRED
        8 -> (solvedBySize[7] ?: 0).coerceAtMost(UNLOCK_8_REQUIRED) to UNLOCK_8_REQUIRED
        else -> 0 to 1
    }

    companion object {
        const val UNLOCK_6_REQUIRED = 2
        const val UNLOCK_7_REQUIRED = 3
        const val UNLOCK_8_REQUIRED = 3
        const val CAMPAIGN_LEVELS_PER_SIZE = 100
    }
}

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val boardTheme: BoardThemeId = BoardThemeId.DEFAULT,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val deadEndAssistEnabled: Boolean = true
)

@Serializable
data class SavedGameSnapshot(
    val spec: PuzzleSpec,
    val path: List<Cell>,
    val elapsedSeconds: Int,
    val hintsUsed: Int,
    val peeksUsed: Int,
    val modeKey: String
)
