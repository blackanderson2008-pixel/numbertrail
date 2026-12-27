package com.jchuang1977.numbertrail.domain.generator

import com.jchuang1977.numbertrail.domain.engine.TrailEngine
import com.jchuang1977.numbertrail.domain.model.BlindConfig
import com.jchuang1977.numbertrail.domain.model.Cell
import com.jchuang1977.numbertrail.domain.model.Direction
import com.jchuang1977.numbertrail.domain.model.GamePhase
import com.jchuang1977.numbertrail.domain.model.PortalPair
import com.jchuang1977.numbertrail.domain.model.PuzzleSpec
import com.jchuang1977.numbertrail.domain.model.WallEdge
import kotlin.math.roundToInt
import kotlin.random.Random

data class GeneratorConfig(
    val id: String,
    val size: Int,
    val numberCount: Int,
    val wallCount: Int,
    val arrowCount: Int = 0,
    val portalPairCount: Int = 0,
    val blindConfig: BlindConfig? = null
)

object PuzzleGenerator {

    fun generate(config: GeneratorConfig, seed: Long): PuzzleSpec {
        require(config.size in 4..9) { "Board size must be between 4 and 9" }
        val rng = Random(seed)

        // 1. Build serpentine Hamiltonian path and randomize with Backbite MCMC
        val basePath = buildSerpentinePath(config.size)
        backbiteShuffle(basePath, config.size, iterations = config.size * config.size * 25, rng = rng)

        // 2. Splice portals cleanly into the Hamiltonian path (guarantees 100% solvability)
        val (solution, portals) = splicePortals(basePath, config.portalPairCount, rng)
        val portalCells = portals.flatMap { listOf(it.first, it.second) }.toSet()

        // 3. Place numbered checkpoints along solution (1 at start, N at end, avoiding portal cells)
        val (checkpoints, actualNumberCount) = placeCheckpoints(
            solution = solution,
            requestedCount = config.numberCount,
            forbiddenCells = portalCells,
            rng = rng
        )

        // 4. Place one-way arrows along non-checkpoint, non-portal orthogonal solution steps
        val arrows = placeArrows(
            solution = solution,
            requestedCount = config.arrowCount,
            checkpoints = checkpoints,
            portalCells = portalCells,
            rng = rng
        )

        // 5. Place walls on orthogonal edges NOT used by solution (prioritizing clue-rich edges)
        val walls = placeWalls(
            solution = solution,
            size = config.size,
            requestedCount = config.wallCount,
            checkpoints = checkpoints,
            rng = rng
        )

        val spec = PuzzleSpec(
            id = config.id,
            seed = seed,
            size = config.size,
            checkpoints = checkpoints,
            numberCount = actualNumberCount,
            walls = walls,
            arrows = arrows,
            portals = portals,
            blindConfig = config.blindConfig,
            solution = solution
        )

        check(TrailEngine.verifySolution(spec)) {
            "Generated puzzle ${config.id} failed solvability self-check (seed=$seed)"
        }
        return spec
    }

    private fun buildSerpentinePath(size: Int): MutableList<Cell> {
        val path = ArrayList<Cell>(size * size)
        for (r in 0 until size) {
            if (r % 2 == 0) {
                for (c in 0 until size) path.add(Cell(r, c))
            } else {
                for (c in size - 1 downTo 0) path.add(Cell(r, c))
            }
        }
        return path
    }

    private fun backbiteShuffle(path: MutableList<Cell>, size: Int, iterations: Int, rng: Random) {
        val len = path.size
        val indexByCell = HashMap<Cell, Int>(len * 2)
        for (i in 0 until len) {
            indexByCell[path[i]] = i
        }

        val neighbors = ArrayList<Cell>(4)
        repeat(iterations) {
            val fromTail = rng.nextBoolean()
            val endpoint = if (fromTail) path[len - 1] else path[0]
            neighbors.clear()
            if (endpoint.row > 0) neighbors.add(Cell(endpoint.row - 1, endpoint.col))
            if (endpoint.row < size - 1) neighbors.add(Cell(endpoint.row + 1, endpoint.col))
            if (endpoint.col > 0) neighbors.add(Cell(endpoint.row, endpoint.col - 1))
            if (endpoint.col < size - 1) neighbors.add(Cell(endpoint.row, endpoint.col + 1))

            val picked = neighbors[rng.nextInt(neighbors.size)]
            val idx = indexByCell[picked] ?: return@repeat

            if (fromTail) {
                if (idx >= len - 2) return@repeat
                reverseSublist(path, indexByCell, idx + 1, len - 1)
            } else {
                if (idx <= 1) return@repeat
                reverseSublist(path, indexByCell, 0, idx - 1)
            }
        }
    }

    private fun reverseSublist(
        path: MutableList<Cell>,
        indexByCell: MutableMap<Cell, Int>,
        from: Int,
        to: Int
    ) {
        var left = from
        var right = to
        while (left < right) {
            val a = path[left]
            val b = path[right]
            path[left] = b
            path[right] = a
            indexByCell[b] = left
            indexByCell[a] = right
            left++
            right--
        }
    }

    private fun splicePortals(
        basePath: List<Cell>,
        portalPairCount: Int,
        rng: Random
    ): Pair<List<Cell>, List<PortalPair>> {
        if (portalPairCount <= 0) return basePath to emptyList()
        val len = basePath.size

        if (portalPairCount >= 2 && len >= 20) {
            // Try 2-portal splice: S1 = [0..a], S2_rev = [b downTo a+1], S3_rev = [len-1 downTo b+1]
            // Portal A: basePath[a] <-> basePath[b], Portal B: basePath[a+1] <-> basePath[len-1]
            val candidates = ArrayList<Pair<Int, Int>>()
            val minA = 3
            val maxA = len / 2 - 2
            for (a in minA..maxA) {
                val minB = a + 4
                val maxB = len - 4
                for (b in minB..maxB) {
                    if (basePath[a].manhattanTo(basePath[b]) >= 2 &&
                        basePath[a + 1].manhattanTo(basePath[len - 1]) >= 2
                    ) {
                        candidates.add(a to b)
                    }
                }
            }
            if (candidates.isNotEmpty()) {
                val (a, b) = candidates[rng.nextInt(candidates.size)]
                val spliced = ArrayList<Cell>(len)
                for (i in 0..a) spliced.add(basePath[i])
                for (i in b downTo a + 1) spliced.add(basePath[i])
                for (i in len - 1 downTo b + 1) spliced.add(basePath[i])

                val portals = listOf(
                    PortalPair(id = 0, first = basePath[a], second = basePath[b]),
                    PortalPair(id = 1, first = basePath[a + 1], second = basePath[len - 1])
                )
                return spliced to portals
            }
        }

        // 1-portal splice: S1 = [0..k], S2_rev = [len-1 downTo k+1]
        // Portal A: basePath[k] <-> basePath[len-1]
        val singleCandidates = (3..(len - 4)).filter { k ->
            basePath[k].manhattanTo(basePath[len - 1]) >= 2
        }
        if (singleCandidates.isNotEmpty()) {
            val k = singleCandidates[rng.nextInt(singleCandidates.size)]
            val spliced = ArrayList<Cell>(len)
            for (i in 0..k) spliced.add(basePath[i])
            for (i in len - 1 downTo k + 1) spliced.add(basePath[i])
            val portal = PortalPair(id = 0, first = basePath[k], second = basePath[len - 1])
            return spliced to listOf(portal)
        }

        return basePath to emptyList()
    }

    private fun placeCheckpoints(
        solution: List<Cell>,
        requestedCount: Int,
        forbiddenCells: Set<Cell>,
        rng: Random
    ): Pair<Map<Cell, Int>, Int> {
        val len = solution.size
        val allowedIndices = (0 until len).filter { solution[it] !in forbiddenCells }
        val count = requestedCount.coerceIn(2, allowedIndices.size)

        val chosenPositions = IntArray(count)
        for (i in 0 until count) {
            var pos = (i.toDouble() * (allowedIndices.size - 1) / (count - 1)).roundToInt()
            if (i in 1 until count - 1) {
                pos = (pos + rng.nextInt(-1, 2)).coerceIn(1, allowedIndices.size - 2)
            }
            chosenPositions[i] = pos
        }
        chosenPositions[0] = 0
        chosenPositions[count - 1] = allowedIndices.size - 1

        // Enforce strict ascending order
        for (i in 1 until count) {
            if (chosenPositions[i] <= chosenPositions[i - 1]) {
                chosenPositions[i] = chosenPositions[i - 1] + 1
            }
        }
        for (i in count - 2 downTo 1) {
            if (chosenPositions[i] >= chosenPositions[i + 1]) {
                chosenPositions[i] = chosenPositions[i + 1] - 1
            }
        }

        val map = LinkedHashMap<Cell, Int>(count)
        chosenPositions.forEachIndexed { idx, allowedPos ->
            val cell = solution[allowedIndices[allowedPos]]
            map[cell] = idx + 1
        }
        return map to count
    }

    private fun placeArrows(
        solution: List<Cell>,
        requestedCount: Int,
        checkpoints: Map<Cell, Int>,
        portalCells: Set<Cell>,
        rng: Random
    ): Map<Cell, Direction> {
        if (requestedCount <= 0) return emptyMap()
        val eligibleIndices = (1 until solution.size - 1).filter { i ->
            val current = solution[i]
            val next = solution[i + 1]
            current !in checkpoints &&
                current !in portalCells &&
                current.isOrthogonalTo(next)
        }.shuffled(rng)

        val arrows = LinkedHashMap<Cell, Direction>()
        val usedIndices = HashSet<Int>()

        // First pass: prefer spaced-out arrows (avoid directly adjacent path indices)
        for (idx in eligibleIndices) {
            if (arrows.size >= requestedCount) break
            if ((idx - 1) in usedIndices || (idx + 1) in usedIndices) continue
            val dir = solution[idx].directionTo(solution[idx + 1]) ?: continue
            arrows[solution[idx]] = dir
            usedIndices.add(idx)
        }
        // Second pass if more needed
        for (idx in eligibleIndices) {
            if (arrows.size >= requestedCount) break
            if (idx in usedIndices) continue
            val dir = solution[idx].directionTo(solution[idx + 1]) ?: continue
            arrows[solution[idx]] = dir
            usedIndices.add(idx)
        }
        return arrows
    }

    private fun placeWalls(
        solution: List<Cell>,
        size: Int,
        requestedCount: Int,
        checkpoints: Map<Cell, Int>,
        rng: Random
    ): Set<WallEdge> {
        if (requestedCount <= 0) return emptySet()

        val usedEdges = HashSet<WallEdge>(solution.size)
        for (i in 0 until solution.size - 1) {
            if (solution[i].isOrthogonalTo(solution[i + 1])) {
                usedEdges.add(WallEdge.of(solution[i], solution[i + 1]))
            }
        }

        val priorityEdges = ArrayList<WallEdge>()
        val normalEdges = ArrayList<WallEdge>()

        for (r in 0 until size) {
            for (c in 0 until size) {
                val cell = Cell(r, c)
                if (c + 1 < size) {
                    val right = Cell(r, c + 1)
                    val edge = WallEdge.of(cell, right)
                    if (edge !in usedEdges) {
                        if (cell in checkpoints || right in checkpoints) {
                            priorityEdges.add(edge)
                        } else {
                            normalEdges.add(edge)
                        }
                    }
                }
                if (r + 1 < size) {
                    val down = Cell(r + 1, c)
                    val edge = WallEdge.of(cell, down)
                    if (edge !in usedEdges) {
                        if (cell in checkpoints || down in checkpoints) {
                            priorityEdges.add(edge)
                        } else {
                            normalEdges.add(edge)
                        }
                    }
                }
            }
        }

        priorityEdges.shuffle(rng)
        normalEdges.shuffle(rng)

        val targetPriority = (requestedCount * 0.6).roundToInt().coerceAtMost(priorityEdges.size)
        val result = LinkedHashSet<WallEdge>(requestedCount)
        result.addAll(priorityEdges.take(targetPriority))
        result.addAll(normalEdges.take(requestedCount - result.size))
        if (result.size < requestedCount) {
            result.addAll(priorityEdges.drop(targetPriority).take(requestedCount - result.size))
        }
        return result
    }
}
