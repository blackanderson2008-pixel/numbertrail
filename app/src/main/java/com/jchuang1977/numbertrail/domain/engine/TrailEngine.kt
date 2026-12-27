package com.jchuang1977.numbertrail.domain.engine

import com.jchuang1977.numbertrail.domain.model.Cell
import com.jchuang1977.numbertrail.domain.model.GamePhase
import com.jchuang1977.numbertrail.domain.model.MoveRejectionReason
import com.jchuang1977.numbertrail.domain.model.PuzzleSpec
import com.jchuang1977.numbertrail.domain.model.TrailState

object TrailEngine {

    fun createInitialState(spec: PuzzleSpec): TrailState {
        return TrailState(
            spec = spec,
            path = emptyList(),
            phase = if (spec.isBlindMode) GamePhase.PREVIEW else GamePhase.PLAYING
        )
    }

    fun startFromPreview(state: TrailState): TrailState {
        if (state.phase != GamePhase.PREVIEW) return state
        return state.copy(phase = GamePhase.PLAYING)
    }

    /**
     * Triggered on initial pointer down (tap or drag start).
     * - If tapping an existing cell in path: truncates trail back to that cell (or before portal pair).
     * - If path is empty and cell is checkpoint 1: starts the trail.
     * - Otherwise attempts to step forward (including Corner Assist).
     */
    fun grab(state: TrailState, cell: Cell): TrailState {
        if (state.phase != GamePhase.PLAYING) return state
        val existingIdx = state.path.indexOf(cell)
        if (existingIdx != -1) {
            return truncateToIndex(state, existingIdx)
        }
        if (state.path.isEmpty()) {
            return if (state.spec.checkpointAt(cell) == 1) {
                evaluateState(
                    state.copy(
                        path = listOf(cell),
                        hintHighlightCells = emptySet(),
                        lastRejection = MoveRejectionReason.NONE,
                        lastRejectedCell = null,
                        expectedNextNumber = null
                    )
                )
            } else {
                state.copy(
                    lastRejection = MoveRejectionReason.WRONG_NUMBER_ORDER,
                    lastRejectedCell = cell,
                    expectedNextNumber = 1
                )
            }
        }
        return stepOrAssist(state, cell)
    }

    /**
     * Triggered continuously as the user drags across cells.
     */
    fun dragTo(state: TrailState, target: Cell): TrailState {
        if (state.phase != GamePhase.PLAYING) return state
        if (state.path.isEmpty()) {
            return if (state.spec.checkpointAt(target) == 1) grab(state, target) else state
        }
        val existingIdx = state.path.indexOf(target)
        if (existingIdx != -1) {
            if (existingIdx == state.path.lastIndex) return state
            return truncateToIndex(state, existingIdx)
        }
        return stepOrAssist(state, target)
    }

    fun undo(state: TrailState): TrailState {
        if (state.path.isEmpty() || state.phase == GamePhase.PREVIEW) return state
        val newPath = popLastAtomicStep(state.spec, state.path)
        return evaluateState(
            state.copy(
                path = newPath,
                phase = GamePhase.PLAYING,
                hintHighlightCells = emptySet(),
                lastRejection = MoveRejectionReason.NONE,
                lastRejectedCell = null,
                expectedNextNumber = null
            )
        )
    }

    fun clear(state: TrailState): TrailState {
        if (state.path.isEmpty()) return state
        return state.copy(
            path = emptyList(),
            phase = if (state.phase == GamePhase.PREVIEW) GamePhase.PREVIEW else GamePhase.PLAYING,
            hintHighlightCells = emptySet(),
            strandedWarningCells = emptySet(),
            lastRejection = MoveRejectionReason.NONE,
            lastRejectedCell = null,
            expectedNextNumber = null
        )
    }

    /**
     * Smart Hint: aligns current trail to the longest matching prefix of spec.solution,
     * then advances 2 atomic steps along the solution and highlights the guided cells.
     */
    fun applySmartHint(state: TrailState): TrailState {
        if (state.phase != GamePhase.PLAYING) return state
        val solution = state.spec.solution
        var matchLen = 0
        while (matchLen < state.path.size && matchLen < solution.size && state.path[matchLen] == solution[matchLen]) {
            matchLen++
        }
        // Ensure we don't split a portal pair at matchLen boundary
        if (matchLen > 0 && matchLen < solution.size) {
            val prevPortal = state.spec.portalAt(solution[matchLen - 1])
            if (prevPortal != null && prevPortal.partnerOf(solution[matchLen - 1]) == solution[matchLen]) {
                matchLen--
            }
        }

        var nextIndex = matchLen
        var stepsRemaining = 2
        val addedCells = LinkedHashSet<Cell>()
        while (stepsRemaining > 0 && nextIndex < solution.size) {
            val cell = solution[nextIndex]
            addedCells.add(cell)
            nextIndex++
            // If cell is a portal entry, also include its partner atomically
            val portal = state.spec.portalAt(cell)
            if (portal != null && nextIndex < solution.size && portal.partnerOf(cell) == solution[nextIndex]) {
                addedCells.add(solution[nextIndex])
                nextIndex++
            }
            stepsRemaining--
        }

        val newPath = solution.take(nextIndex)
        return evaluateState(
            state.copy(
                path = newPath,
                hintsUsed = state.hintsUsed + 1,
                hintHighlightCells = addedCells,
                lastRejection = MoveRejectionReason.NONE,
                lastRejectedCell = null,
                expectedNextNumber = null
            )
        )
    }

    fun verifySolution(spec: PuzzleSpec): Boolean {
        if (spec.solution.size != spec.totalCells) return false
        if (spec.solution.toSet().size != spec.totalCells) return false
        var state = TrailState(spec = spec, path = emptyList(), phase = GamePhase.PLAYING)
        var i = 0
        while (i < spec.solution.size) {
            val cell = spec.solution[i]
            state = if (i == 0) grab(state, cell) else dragTo(state, cell)
            if (state.lastRejection != MoveRejectionReason.NONE) return false
            // If cell was a portal entry, dragTo already appended its partner at i+1
            val portal = spec.portalAt(cell)
            if (portal != null && i + 1 < spec.solution.size && portal.partnerOf(cell) == spec.solution[i + 1]) {
                i += 2
            } else {
                i += 1
            }
        }
        return state.phase == GamePhase.WON && state.path == spec.solution
    }

    private fun stepOrAssist(state: TrailState, target: Cell): TrailState {
        val head = state.path.last()
        val dist = head.manhattanTo(target)
        if (dist == 1) {
            return tryStepSingle(state, target)
        }
        // Corner Assist: if finger jumped diagonally across a corner (manhattan == 2, row & col both differ by 1)
        if (dist == 2 && head.row != target.row && head.col != target.col) {
            val bridgeA = Cell(head.row, target.col)
            val bridgeB = Cell(target.row, head.col)
            val validResults = ArrayList<TrailState>(2)

            for (bridge in listOf(bridgeA, bridgeB)) {
                val midState = tryStepSingle(state, bridge)
                if (midState.lastRejection == MoveRejectionReason.NONE && midState.path.size > state.path.size) {
                    // Only chain to target if bridge didn't teleport us elsewhere
                    if (midState.path.last() == bridge) {
                        val finalState = tryStepSingle(midState, target)
                        if (finalState.lastRejection == MoveRejectionReason.NONE && finalState.path.size > midState.path.size) {
                            validResults.add(finalState)
                        }
                    }
                }
            }
            if (validResults.size == 1) {
                return validResults.first()
            }
        }
        return state
    }

    private fun tryStepSingle(state: TrailState, target: Cell): TrailState {
        val spec = state.spec
        val head = state.path.last()

        if (!head.isOrthogonalTo(target)) {
            return state.copy(lastRejection = MoveRejectionReason.NOT_ADJACENT, lastRejectedCell = target)
        }

        // 1. Wall check
        if (spec.isWallBetween(head, target)) {
            return state.copy(lastRejection = MoveRejectionReason.WALL_BLOCKED, lastRejectedCell = target)
        }

        // 2. Outgoing one-way arrow check on current head
        val headArrow = spec.arrowAt(head)
        if (headArrow != null && head.step(headArrow) != target) {
            return state.copy(lastRejection = MoveRejectionReason.ARROW_EXIT_LOCKED, lastRejectedCell = target)
        }

        // 3. Incoming one-way arrow reverse check on target
        val targetArrow = spec.arrowAt(target)
        if (targetArrow != null && target.step(targetArrow) == head) {
            return state.copy(lastRejection = MoveRejectionReason.ARROW_ENTRY_REVERSE, lastRejectedCell = target)
        }

        // 4. Number checkpoint order check
        val targetNumber = spec.checkpointAt(target)
        if (targetNumber != null) {
            val expected = state.highestCheckpointVisited + 1
            if (targetNumber != expected) {
                return state.copy(
                    lastRejection = MoveRejectionReason.WRONG_NUMBER_ORDER,
                    lastRejectedCell = target,
                    expectedNextNumber = expected
                )
            }
            // Final checkpoint must close the entire board
            if (targetNumber == spec.numberCount && state.path.size + 1 < spec.totalCells) {
                return state.copy(
                    lastRejection = MoveRejectionReason.FINAL_NUMBER_TOO_EARLY,
                    lastRejectedCell = target,
                    expectedNextNumber = spec.numberCount
                )
            }
        }

        // 5. Portal handling: stepping into one portal atomically teleports to its partner
        val portal = spec.portalAt(target)
        val updatedPath = if (portal != null) {
            val partner = portal.partnerOf(target)!!
            if (partner in state.path) {
                return state.copy(lastRejection = MoveRejectionReason.NOT_ADJACENT, lastRejectedCell = target)
            }
            state.path + target + partner
        } else {
            state.path + target
        }

        return evaluateState(
            state.copy(
                path = updatedPath,
                hintHighlightCells = emptySet(),
                lastRejection = MoveRejectionReason.NONE,
                lastRejectedCell = null,
                expectedNextNumber = null
            )
        )
    }

    private fun truncateToIndex(state: TrailState, index: Int): TrailState {
        var cutEnd = index
        // If user tapped/dragged onto a portal ENTRY cell whose next cell in path is its partner,
        // pop the portal entry too so the trail head never stalls inside a portal entrance.
        if (cutEnd < state.path.lastIndex) {
            val cell = state.path[cutEnd]
            val nextCell = state.path[cutEnd + 1]
            val portal = state.spec.portalAt(cell)
            if (portal != null && portal.partnerOf(cell) == nextCell) {
                cutEnd -= 1
            }
        }
        val truncated = if (cutEnd < 0) emptyList() else state.path.subList(0, cutEnd + 1).toList()
        return evaluateState(
            state.copy(
                path = truncated,
                phase = GamePhase.PLAYING,
                hintHighlightCells = emptySet(),
                lastRejection = MoveRejectionReason.NONE,
                lastRejectedCell = null,
                expectedNextNumber = null
            )
        )
    }

    private fun popLastAtomicStep(spec: PuzzleSpec, path: List<Cell>): List<Cell> {
        if (path.size >= 2) {
            val last = path.last()
            val prev = path[path.size - 2]
            val portal = spec.portalAt(last)
            if (portal != null && portal.partnerOf(last) == prev) {
                return path.dropLast(2)
            }
        }
        return path.dropLast(1)
    }

    private fun evaluateState(state: TrailState): TrailState {
        val won = isWin(state.spec, state.path)
        val stranded = if (won || state.path.size < 2) {
            emptySet()
        } else {
            detectUnreachableCells(state.spec, state.path)
        }
        return state.copy(
            phase = if (won) GamePhase.WON else GamePhase.PLAYING,
            strandedWarningCells = stranded
        )
    }

    /**
     * Lightweight BFS from the current trail head over unvisited cells (respecting walls & portals).
     * Any unvisited cell that cannot be reached from the head is guaranteed stranded (dead-end split).
     */
    fun detectUnreachableCells(spec: PuzzleSpec, path: List<Cell>): Set<Cell> {
        if (path.isEmpty() || path.size >= spec.totalCells) return emptySet()
        val visitedInPath = path.toHashSet()
        val head = path.last()

        val reachable = HashSet<Cell>(spec.totalCells)
        val queue = ArrayDeque<Cell>()
        reachable.add(head)
        queue.add(head)

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            // Orthogonal moves
            val dr = intArrayOf(-1, 1, 0, 0)
            val dc = intArrayOf(0, 0, -1, 1)
            for (k in 0..3) {
                val nr = cur.row + dr[k]
                val nc = cur.col + dc[k]
                if (nr !in 0 until spec.size || nc !in 0 until spec.size) continue
                val next = Cell(nr, nc)
                if (next in visitedInPath || next in reachable) continue
                if (spec.isWallBetween(cur, next)) continue
                reachable.add(next)
                queue.add(next)
                // If next is a portal, its partner is also reachable!
                val portal = spec.portalAt(next)
                val partner = portal?.partnerOf(next)
                if (partner != null && partner !in visitedInPath && partner !in reachable) {
                    reachable.add(partner)
                    queue.add(partner)
                }
            }
        }

        val stranded = LinkedHashSet<Cell>()
        for (r in 0 until spec.size) {
            for (c in 0 until spec.size) {
                val cell = Cell(r, c)
                if (cell !in visitedInPath && cell !in reachable) {
                    stranded.add(cell)
                }
            }
        }
        return stranded
    }

    private fun isWin(spec: PuzzleSpec, path: List<Cell>): Boolean {
        if (path.size != spec.totalCells) return false
        var expectedNumber = 1
        for (cell in path) {
            val num = spec.checkpointAt(cell)
            if (num != null) {
                if (num != expectedNumber) return false
                expectedNumber++
            }
        }
        return expectedNumber == spec.numberCount + 1 && spec.checkpointAt(path.last()) == spec.numberCount
    }
}
