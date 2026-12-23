package com.zellige.core

import com.zellige.core.engine.BoardEngine
import com.zellige.core.levels.LevelCatalog
import com.zellige.core.model.ActionResult
import com.zellige.core.model.Board
import com.zellige.core.model.GameSessionState
import com.zellige.core.model.IgnoreReason
import com.zellige.core.model.LevelConfig
import com.zellige.core.model.Puzzle
import com.zellige.core.model.TileKind
import com.zellige.core.model.TileMotif
import com.zellige.core.model.TilePalette
import com.zellige.core.model.TileState
import com.zellige.core.scoring.StarRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardEngineTest {

    private val kA = TileKind(TileMotif.CORNER_PETAL, TilePalette.BLUE_GOLD)
    private val kB = TileKind(TileMotif.DIAGONAL_SPLIT, TilePalette.OCHRE_BLUE)
    private val kC = TileKind(TileMotif.EIGHT_STAR, TilePalette.EMERALD_GOLD)

    private fun simpleRotatePuzzle(): Puzzle {
        val target = Board(
            size = 3,
            cells = listOf(
                TileState(kA, 0), TileState(kA, 1), TileState(kC, 0),
                TileState(kB, 2), TileState(kA, 3), TileState(kB, 0),
                TileState(kC, 0), TileState(kB, 1), TileState(kA, 0),
            ),
        )
        // Rotate cell 0 back by 1 (needs 1 CW tap) and cell 1 back by 2 (needs 2 CW taps).
        val initial = target
            .withRotatedTile(0).withRotatedTile(0).withRotatedTile(0)
            .withRotatedTile(1).withRotatedTile(1)
        val config = LevelConfig(
            number = 1,
            size = 3,
            swapsEnabled = false,
            seed = 42L,
            distinctKindsTarget = 3,
            rotationScrambleMin = 2,
            rotationScrambleMax = 2,
            swapScrambleCount = 0,
            minMismatchedTiles = 2,
            minOptimalMoves = 3,
        )
        return Puzzle(config, target, initial, parMoves = 3)
    }

    private fun simpleSwapPuzzle(): Puzzle {
        val target = Board(
            size = 3,
            cells = listOf(
                TileState(kA, 0), TileState(kB, 0), TileState(kC, 0),
                TileState(kB, 1), TileState(kA, 2), TileState(kC, 0),
                TileState(kA, 3), TileState(kB, 2), TileState(kC, 0),
            ),
        )
        // Swap cells 0 and 1, and rotate cell 0 (now kB) once.
        val initial = target.withSwappedTiles(0, 1).withRotatedTile(4)
        val config = LevelConfig(
            number = 11,
            size = 3,
            swapsEnabled = true,
            seed = 99L,
            distinctKindsTarget = 3,
            rotationScrambleMin = 1,
            rotationScrambleMax = 2,
            swapScrambleCount = 1,
            minMismatchedTiles = 2,
            minOptimalMoves = 2,
        )
        return Puzzle(config, target, initial, parMoves = 4)
    }

    @Test
    fun rotateAndUndoWorkCorrectly() {
        var state = BoardEngine.startSession(simpleRotatePuzzle())
        assertEquals(0, state.moves)
        assertFalse(state.canUndo)

        val r1 = BoardEngine.rotateTile(state, 0) as ActionResult.Updated
        state = r1.state
        assertEquals(1, state.moves)
        assertTrue(state.canUndo)
        assertEquals(0, state.board.cells[0].normalizedRotation)

        val u1 = BoardEngine.undo(state) as ActionResult.Updated
        state = u1.state
        assertEquals(0, state.moves)
        assertFalse(state.canUndo)
        assertEquals(state.puzzle.initialBoard, state.board)
    }

    @Test
    fun swapsDisabledBeforeLevel11() {
        val state = BoardEngine.startSession(simpleRotatePuzzle())
        val result = BoardEngine.swapTiles(state, 0, 1)
        assertTrue(result is ActionResult.Ignored)
        assertEquals(IgnoreReason.SWAPS_DISABLED, (result as ActionResult.Ignored).reason)
    }

    @Test
    fun swapAndUndoWorkFromLevel11() {
        var state = BoardEngine.startSession(simpleSwapPuzzle())
        val swapRes = BoardEngine.swapTiles(state, 0, 1) as ActionResult.Updated
        state = swapRes.state
        assertEquals(1, state.moves)
        assertEquals(kA, state.board.cells[0].kind)
        assertEquals(kB, state.board.cells[1].kind)

        val undoRes = BoardEngine.undo(state) as ActionResult.Updated
        assertEquals(0, undoRes.state.moves)
        assertEquals(state.puzzle.initialBoard, undoRes.state.board)
    }

    @Test
    fun hintStartsAtThreeFixesAndLocksWithoutMovesAndKeepsEarlierUndo() {
        var state = BoardEngine.startSession(simpleRotatePuzzle())
        assertEquals(GameSessionState.INITIAL_FREE_HINTS, state.hintsAvailable)
        assertEquals(3, state.hintsAvailable)

        // Make an earlier move on an unrelated tile (cell 8), then rotate cell 0 twice
        // so cell 0 is still mismatched (rotation 3 -> 0 -> 1) when the hint fixes and locks cell 0.
        val cell8Before = state.board.cells[8]
        state = (BoardEngine.rotateTile(state, 8) as ActionResult.Updated).state
        state = (BoardEngine.rotateTile(state, 0) as ActionResult.Updated).state
        state = (BoardEngine.rotateTile(state, 0) as ActionResult.Updated).state
        assertEquals(3, state.moves)
        assertTrue(state.canUndo)

        val hintRes = BoardEngine.useHint(state) as ActionResult.Updated
        state = hintRes.state

        assertEquals("Hint must add 0 moves", 3, state.moves)
        assertEquals("Hint must decrement available hints", 2, state.hintsAvailable)
        assertEquals(1, state.hintsUsedThisLevel)
        assertTrue(state.usedHint)
        assertEquals(1, state.lockedIndices.size)

        val lockedCell = state.lockedIndices.first()
        assertEquals(0, lockedCell)
        assertTrue(state.board.cells[lockedCell].matchesVisually(state.puzzle.target.cells[lockedCell]))

        // Earlier move on cell 8 MUST stay undoable; moves on locked cell 0 are dropped.
        assertTrue(state.canUndo)
        state = (BoardEngine.undo(state) as ActionResult.Updated).state
        assertEquals("Undo must revert cell 8", cell8Before, state.board.cells[8])
        assertTrue("Locked tile must not change on undo", state.lockedIndices.contains(lockedCell))
        assertTrue(state.board.cells[lockedCell].matchesVisually(state.puzzle.target.cells[lockedCell]))
        assertEquals(2, state.moves)

        // No further undoable moves remain; hint itself cannot be undone.
        assertFalse(state.canUndo)
        val undoRes = BoardEngine.undo(state)
        assertTrue(undoRes is ActionResult.Ignored)
        assertEquals(IgnoreReason.NOTHING_TO_UNDO, (undoRes as ActionResult.Ignored).reason)

        // Locked tile cannot be rotated.
        val rotateLocked = BoardEngine.rotateTile(state, lockedCell)
        assertTrue(rotateLocked is ActionResult.Ignored)
        assertEquals(IgnoreReason.TILE_LOCKED, (rotateLocked as ActionResult.Ignored).reason)

        // Subsequent move on unlocked tile can still be undone without touching locked tile.
        val unlocked = (0 until 9).first { it != lockedCell }
        state = (BoardEngine.rotateTile(state, unlocked) as ActionResult.Updated).state
        assertTrue(state.canUndo)
        state = (BoardEngine.undo(state) as ActionResult.Updated).state
        assertTrue(state.lockedIndices.contains(lockedCell))
        assertTrue(state.board.cells[lockedCell].matchesVisually(state.puzzle.target.cells[lockedCell]))
    }

    @Test
    fun swapHintPreservesEarlierUndoAndRemapsWithoutTouchingLockedTile() {
        // Initial board: cell 0 has kB (wants kA), cell 1 has kA (wants kB), cell 4 rotated once.
        val target = Board(
            size = 3,
            cells = listOf(
                TileState(kA, 0), TileState(kB, 0), TileState(kC, 0),
                TileState(kB, 1), TileState(kA, 2), TileState(kC, 0),
                TileState(kA, 3), TileState(kB, 2), TileState(kC, 0),
            ),
        )
        // Start with cells 0 and 1 swapped (so hint must use a swap to fix cell 0),
        // and cell 8 is kC so we can make an unrelated move before hint.
        val initial = target.withSwappedTiles(0, 1)
        val config = LevelConfig(
            number = 11,
            size = 3,
            swapsEnabled = true,
            seed = 123L,
            distinctKindsTarget = 3,
            rotationScrambleMin = 1,
            rotationScrambleMax = 2,
            swapScrambleCount = 1,
            minMismatchedTiles = 2,
            minOptimalMoves = 1,
        )
        var state = BoardEngine.startSession(Puzzle(config, target, initial, parMoves = 3))

        // Player swaps (0, 2) -> puts kC at 0, kB at 2, kA stays at 1.
        // Then rotates unrelated cell 8.
        val cell8Before = state.board.cells[8]
        state = (BoardEngine.swapTiles(state, 0, 2) as ActionResult.Updated).state
        state = (BoardEngine.rotateTile(state, 8) as ActionResult.Updated).state
        assertEquals(2, state.moves)

        // Hint fixes cell 0 by swapping cell 0 (kC) with donor cell 1 (kA), then locks cell 0.
        // Remapped earlier move Swap(0, 2) becomes Swap(1, 2) — does not touch locked cell 0!
        state = (BoardEngine.useHint(state) as ActionResult.Updated).state
        val locked = state.lockedIndices.first()
        assertEquals(0, locked)
        assertTrue(state.board.cells[0].matchesVisually(target.cells[0]))
        assertEquals(TileState(kC, 0), state.board.cells[1])
        assertEquals(TileState(kB, 0), state.board.cells[2])

        // 1st Undo reverts unrelated Rotate(8).
        assertTrue(state.canUndo)
        state = (BoardEngine.undo(state) as ActionResult.Updated).state
        assertEquals(cell8Before, state.board.cells[8])
        assertTrue(state.board.cells[0].matchesVisually(target.cells[0]))

        // 2nd Undo reverts remapped Swap(1, 2) -> restores kB at cell 1 and kC at cell 2,
        // while locked cell 0 remains untouched!
        assertTrue(state.canUndo)
        state = (BoardEngine.undo(state) as ActionResult.Updated).state
        assertEquals(TileState(kB, 0), state.board.cells[1])
        assertEquals(TileState(kC, 0), state.board.cells[2])
        assertTrue("Locked cell 0 must stay locked and solved", 0 in state.lockedIndices)
        assertTrue(state.board.cells[0].matchesVisually(target.cells[0]))
        assertFalse(state.canUndo)
    }

    @Test
    fun swapHintDropsEarlierRotateOnDonorSoLockedTileNeverChanges() {
        val target = Board(
            size = 3,
            cells = listOf(
                TileState(kA, 0), TileState(kB, 0), TileState(kC, 0),
                TileState(kB, 1), TileState(kA, 2), TileState(kC, 0),
                TileState(kA, 3), TileState(kB, 2), TileState(kC, 0),
            ),
        )
        // Swap (0, 1) AND (6, 7) so every mismatch is a kind mismatch (no rotation-only cell)
        // and the board remains unsolved after fixing cell 0, forcing the hint to swap cell 0 with cell 1.
        val initial = target.withSwappedTiles(0, 1).withSwappedTiles(6, 7)
        val config = LevelConfig(
            number = 11,
            size = 3,
            swapsEnabled = true,
            seed = 124L,
            distinctKindsTarget = 3,
            rotationScrambleMin = 1,
            rotationScrambleMax = 2,
            swapScrambleCount = 1,
            minMismatchedTiles = 2,
            minOptimalMoves = 1,
        )
        var state = BoardEngine.startSession(Puzzle(config, target, initial, parMoves = 2))
        // Rotate unrelated cell 8 (4-fold kC) and cell 1 (donor kA) before using a swap hint.
        val cell8Before = state.board.cells[8]
        state = (BoardEngine.rotateTile(state, 8) as ActionResult.Updated).state
        state = (BoardEngine.rotateTile(state, 1) as ActionResult.Updated).state

        // Swap hint fixes cell 0 by swapping with donor cell 1 and locks cell 0.
        state = (BoardEngine.useHint(state) as ActionResult.Updated).state
        assertEquals(setOf(0), state.lockedIndices)
        assertTrue(state.board.cells[0].matchesVisually(state.puzzle.target.cells[0]))
        val lockedTile = state.board.cells[0]
        val cell1AfterHint = state.board.cells[1]

        // Undo must skip the remapped Rotate(0) (which would touch locked cell 0)
        // and directly undo the earlier unrelated Rotate(8).
        assertTrue(state.canUndo)
        state = (BoardEngine.undo(state) as ActionResult.Updated).state
        assertEquals(cell8Before, state.board.cells[8])
        assertEquals("Cell 1 must not be wrongly rotated", cell1AfterHint, state.board.cells[1])
        assertEquals("Locked cell 0 must not change", lockedTile, state.board.cells[0])
        assertFalse(state.canUndo)
    }

    @Test
    fun hintFixesWrongKindOnSwapPuzzleAndBlocksSwapOnLockedTile() {
        var state = BoardEngine.startSession(simpleSwapPuzzle())
        val hintRes = BoardEngine.useHint(state) as ActionResult.Updated
        state = hintRes.state
        val locked = state.lockedIndices.first()
        assertTrue(state.board.cells[locked].matchesVisually(state.puzzle.target.cells[locked]))

        val other = (0 until 9).first { it != locked }
        val swapLocked = BoardEngine.swapTiles(state, locked, other)
        assertTrue(swapLocked is ActionResult.Ignored)
        assertEquals(IgnoreReason.TILE_LOCKED, (swapLocked as ActionResult.Ignored).reason)
    }

    @Test
    fun hintRejectedWhenBalanceIsZero() {
        val state = BoardEngine.startSession(simpleRotatePuzzle(), hintsAvailable = 0)
        assertFalse(state.canUseHint)
        val res = BoardEngine.useHint(state)
        assertTrue(res is ActionResult.Ignored)
        assertEquals(IgnoreReason.NO_HINTS_AVAILABLE, (res as ActionResult.Ignored).reason)
    }

    @Test
    fun restartResetsBoardAndLocksWithoutRefundingHintsAndKeepsStarCap() {
        var state = BoardEngine.startSession(simpleRotatePuzzle(), hintsAvailable = 3)
        state = (BoardEngine.rotateTile(state, 0) as ActionResult.Updated).state
        state = (BoardEngine.useHint(state) as ActionResult.Updated).state
        assertEquals(2, state.hintsAvailable)
        assertEquals(1, state.hintsUsedThisLevel)
        assertTrue(state.usedHint)
        assertEquals(1, state.lockedIndices.size)

        var restarted = BoardEngine.restart(state)
        assertEquals(state.puzzle.initialBoard, restarted.board)
        assertEquals(0, restarted.moves)
        assertTrue(restarted.lockedIndices.isEmpty())
        assertFalse(restarted.canUndo)
        assertEquals("Hint usage flag must stay after restart", 1, restarted.hintsUsedThisLevel)
        assertTrue("usedHint must stay true after restart", restarted.usedHint)
        assertEquals("Spent hints must not be refunded on restart", 2, restarted.hintsAvailable)

        // Now solve cleanly at exact par (3 moves) with no additional hints:
        // cell 0 needs 1 CW tap, cell 1 needs 2 CW taps.
        restarted = (BoardEngine.rotateTile(restarted, 0) as ActionResult.Updated).state
        restarted = (BoardEngine.rotateTile(restarted, 1) as ActionResult.Updated).state
        restarted = (BoardEngine.rotateTile(restarted, 1) as ActionResult.Updated).state
        assertTrue(restarted.isSolved)
        assertEquals(3, restarted.moves)
        assertEquals(
            "2-star cap must still apply after restarting a hinted level",
            2,
            StarRating.calculate(restarted.moves, restarted.puzzle.parMoves, restarted.usedHint),
        )
    }

    @Test
    fun solvingWithHintCapsEarnedStarsAtTwo() {
        var state = BoardEngine.startSession(simpleRotatePuzzle())
        // Use 2 hints to fix the two mismatched tiles (cell 0 and cell 1).
        state = (BoardEngine.useHint(state) as ActionResult.Updated).state
        state = (BoardEngine.useHint(state) as ActionResult.Updated).state
        assertTrue(state.isSolved)
        assertEquals(0, state.moves)
        assertEquals(2, StarRating.calculate(state.moves, state.puzzle.parMoves, state.usedHint))
    }

    @Test
    fun level11AllowsSwapsAndLevel10DoesNot() {
        val l10 = LevelCatalog.generateLevel(10)
        val l11 = LevelCatalog.generateLevel(11)
        assertFalse(l10.config.swapsEnabled)
        assertTrue(l11.config.swapsEnabled)
    }
}
