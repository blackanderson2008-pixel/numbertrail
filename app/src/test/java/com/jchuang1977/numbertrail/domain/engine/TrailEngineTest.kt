package com.jchuang1977.numbertrail.domain.engine

import com.jchuang1977.numbertrail.domain.model.Cell
import com.jchuang1977.numbertrail.domain.model.Direction
import com.jchuang1977.numbertrail.domain.model.GamePhase
import com.jchuang1977.numbertrail.domain.model.MoveRejectionReason
import com.jchuang1977.numbertrail.domain.model.PortalPair
import com.jchuang1977.numbertrail.domain.model.PuzzleSpec
import com.jchuang1977.numbertrail.domain.model.WallEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailEngineTest {

    // 3x3 custom deterministic board for rule verification:
    // Path: (0,0)[1] -> (0,1)[ARROW RIGHT] -> (0,2)[PORTAL A1] => (2,0)[PORTAL A2]
    //       -> (2,1)[2] -> (2,2) -> (1,2) -> (1,1) -> (1,0)[3]
    private fun sampleSpec(): PuzzleSpec {
        val solution = listOf(
            Cell(0, 0),
            Cell(0, 1),
            Cell(0, 2),
            Cell(2, 0),
            Cell(2, 1),
            Cell(2, 2),
            Cell(1, 2),
            Cell(1, 1),
            Cell(1, 0)
        )
        return PuzzleSpec(
            id = "test_3x3",
            seed = 1L,
            size = 3,
            checkpoints = mapOf(
                Cell(0, 0) to 1,
                Cell(2, 1) to 2,
                Cell(1, 0) to 3
            ),
            numberCount = 3,
            walls = setOf(WallEdge.of(Cell(0, 0), Cell(1, 0))),
            arrows = mapOf(Cell(0, 1) to Direction.RIGHT),
            portals = listOf(PortalPair(0, Cell(0, 2), Cell(2, 0))),
            solution = solution
        )
    }

    @Test
    fun wallBlocksMovementAndReportsReason() {
        var state = TrailEngine.createInitialState(sampleSpec())
        state = TrailEngine.grab(state, Cell(0, 0))
        state = TrailEngine.dragTo(state, Cell(1, 0))
        assertEquals(MoveRejectionReason.WALL_BLOCKED, state.lastRejection)
        assertEquals(1, state.path.size)
    }

    @Test
    fun oneWayArrowEnforcesExitDirection() {
        var state = TrailEngine.createInitialState(sampleSpec())
        state = TrailEngine.grab(state, Cell(0, 0))
        state = TrailEngine.dragTo(state, Cell(0, 1))
        // Arrow at (0,1) points RIGHT; trying to go DOWN to (1,1) must be rejected
        state = TrailEngine.dragTo(state, Cell(1, 1))
        assertEquals(MoveRejectionReason.ARROW_EXIT_LOCKED, state.lastRejection)
        assertEquals(listOf(Cell(0, 0), Cell(0, 1)), state.path)
    }

    @Test
    fun portalTeleportsAtomicallyAndUndoesAtomically() {
        var state = TrailEngine.createInitialState(sampleSpec())
        state = TrailEngine.grab(state, Cell(0, 0))
        state = TrailEngine.dragTo(state, Cell(0, 1))
        state = TrailEngine.dragTo(state, Cell(0, 2)) // Portal A1 -> auto-appends A2 (2,0)
        assertEquals(listOf(Cell(0, 0), Cell(0, 1), Cell(0, 2), Cell(2, 0)), state.path)

        // Undo must pop both (2,0) and (0,2)
        val undone = TrailEngine.undo(state)
        assertEquals(listOf(Cell(0, 0), Cell(0, 1)), undone.path)

        // Backtracking onto portal entry (0,2) must also pop portal entry cleanly
        val truncated = TrailEngine.grab(state, Cell(0, 2))
        assertEquals(listOf(Cell(0, 0), Cell(0, 1)), truncated.path)
    }

    @Test
    fun cornerAssistBridgesDiagonalSwipeSmoothly() {
        var state = TrailEngine.createInitialState(sampleSpec())
        state = TrailEngine.grab(state, Cell(0, 0))
        state = TrailEngine.dragTo(state, Cell(0, 1))
        state = TrailEngine.dragTo(state, Cell(0, 2)) // lands at (2,0)
        state = TrailEngine.dragTo(state, Cell(2, 1))
        // Diagonal jump from (2,1) to (1,2): (1,1) is valid? Wait (2,2) and (1,1) both valid;
        // let's advance to (2,2) and test diagonal jump from (2,2) to (1,1) where only (1,2) is unvisited
        state = TrailEngine.dragTo(state, Cell(2, 2))
        state = TrailEngine.dragTo(state, Cell(1, 1)) // Corner Assist bridges via (1,2)!
        assertEquals(Cell(1, 1), state.path.last())
        assertTrue(Cell(1, 2) in state.path)
    }

    @Test
    fun smartHintTrimsDivergenceAndAdvancesTowardSolution() {
        var state = TrailEngine.createInitialState(sampleSpec())
        state = TrailEngine.applySmartHint(state)
        assertEquals(1, state.hintsUsed)
        assertEquals(listOf(Cell(0, 0), Cell(0, 1)), state.path)

        // Advance through portal cleanly via hint
        state = TrailEngine.applySmartHint(state)
        assertEquals(listOf(Cell(0, 0), Cell(0, 1), Cell(0, 2), Cell(2, 0), Cell(2, 1)), state.path)

        // Keep applying hint until WON
        repeat(4) { state = TrailEngine.applySmartHint(state) }
        assertEquals(GamePhase.WON, state.phase)
    }
}
