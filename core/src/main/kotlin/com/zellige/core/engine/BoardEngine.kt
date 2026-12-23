package com.zellige.core.engine

import com.zellige.core.model.ActionResult
import com.zellige.core.model.Board
import com.zellige.core.model.GameSessionState
import com.zellige.core.model.IgnoreReason
import com.zellige.core.model.Move
import com.zellige.core.model.Puzzle

/**
 * Pure game rules engine for rotating, swapping, undoing, restarting, and hinting.
 */
object BoardEngine {

    fun startSession(
        puzzle: Puzzle,
        hintsAvailable: Int = GameSessionState.INITIAL_FREE_HINTS,
    ): GameSessionState = GameSessionState(
        puzzle = puzzle,
        board = puzzle.initialBoard,
        hintsAvailable = hintsAvailable.coerceAtLeast(0),
    )

    fun rotateTile(state: GameSessionState, index: Int): ActionResult {
        if (state.isSolved) return ActionResult.Ignored(state, IgnoreReason.ALREADY_SOLVED)
        if (index !in state.board.cells.indices) {
            return ActionResult.Ignored(state, IgnoreReason.INVALID_INDEX)
        }
        if (index in state.lockedIndices) {
            return ActionResult.Ignored(state, IgnoreReason.TILE_LOCKED)
        }
        val nextBoard = state.board.withRotatedTile(index)
        return ActionResult.Updated(
            state.copy(
                board = nextBoard,
                moves = state.moves + 1,
                undoStack = state.undoStack + Move.Rotate(index),
            )
        )
    }

    fun swapTiles(state: GameSessionState, indexA: Int, indexB: Int): ActionResult {
        if (state.isSolved) return ActionResult.Ignored(state, IgnoreReason.ALREADY_SOLVED)
        if (!state.puzzle.config.swapsEnabled) {
            return ActionResult.Ignored(state, IgnoreReason.SWAPS_DISABLED)
        }
        if (indexA !in state.board.cells.indices || indexB !in state.board.cells.indices) {
            return ActionResult.Ignored(state, IgnoreReason.INVALID_INDEX)
        }
        if (indexA == indexB) return ActionResult.Ignored(state, IgnoreReason.SAME_TILE)
        if (indexA in state.lockedIndices || indexB in state.lockedIndices) {
            return ActionResult.Ignored(state, IgnoreReason.TILE_LOCKED)
        }
        val nextBoard = state.board.withSwappedTiles(indexA, indexB)
        return ActionResult.Updated(
            state.copy(
                board = nextBoard,
                moves = state.moves + 1,
                undoStack = state.undoStack + Move.Swap(indexA, indexB),
            )
        )
    }

    /**
     * Undoes the last player move that does not affect a locked tile.
     * Locked tiles fixed by a hint are never changed by Undo.
     */
    fun undo(state: GameSessionState): ActionResult {
        if (state.isSolved) return ActionResult.Ignored(state, IgnoreReason.ALREADY_SOLVED)
        val nextIndex = state.undoStack.indexOfLast { !touchesLocked(it, state.lockedIndices) }
        if (nextIndex < 0) {
            return ActionResult.Ignored(state, IgnoreReason.NOTHING_TO_UNDO)
        }
        val moveToUndo = state.undoStack[nextIndex]
        val revertedBoard = applyInverse(state.board, moveToUndo)
        return ActionResult.Updated(
            state.copy(
                board = revertedBoard,
                moves = (state.moves - 1).coerceAtLeast(0),
                undoStack = state.undoStack.take(nextIndex),
            )
        )
    }

    /**
     * Restarts the current puzzle attempt.
     * - Spent hints are NOT refunded to [GameSessionState.hintsAvailable].
     * - [GameSessionState.hintsUsedThisLevel] is preserved so the 2-star cap stays after restart.
     * - Board, locks, moves, and undo stack reset.
     */
    fun restart(state: GameSessionState): GameSessionState = GameSessionState(
        puzzle = state.puzzle,
        board = state.puzzle.initialBoard,
        lockedIndices = emptySet(),
        moves = 0,
        hintsAvailable = state.hintsAvailable,
        hintsUsedThisLevel = state.hintsUsedThisLevel,
        undoStack = emptyList(),
    )

    /**
     * Uses one available hint to fix one currently mismatched tile and lock it.
     * - Adds 0 moves
     * - Locks the fixed tile so it cannot be rotated, swapped, or changed by undo
     * - Preserves earlier undoable moves (remapping indices across a hint swap
     *   and dropping entries that would modify the locked tile)
     * - Increments [GameSessionState.hintsUsedThisLevel] (caps level stars at 2,
     *   persisted across restarts)
     */
    fun useHint(state: GameSessionState): ActionResult {
        if (state.isSolved) return ActionResult.Ignored(state, IgnoreReason.ALREADY_SOLVED)
        if (state.hintsAvailable <= 0) {
            return ActionResult.Ignored(state, IgnoreReason.NO_HINTS_AVAILABLE)
        }
        val target = state.puzzle.target
        val mismatched = state.board.mismatchedIndices(target)
            .filter { it !in state.lockedIndices }
        if (mismatched.isEmpty()) {
            return ActionResult.Ignored(state, IgnoreReason.ALREADY_SOLVED)
        }

        // Prefer fixing a tile whose kind is already in the right spot first,
        // or a tile that needs a swap if all misplaced tiles have wrong kinds.
        val fixIndex = mismatched.firstOrNull { i ->
            state.board.cells[i].kind == target.cells[i].kind
        } ?: mismatched.first()

        val desiredTile = target.cells[fixIndex]
        val newLockedIndices = state.lockedIndices + fixIndex
        val nextBoard: Board
        val updatedUndoStack: List<Move>

        if (state.board.cells[fixIndex].kind == desiredTile.kind) {
            val updated = state.board.cells.toMutableList()
            updated[fixIndex] = updated[fixIndex].withRotation(desiredTile.normalizedRotation)
            nextBoard = state.board.copy(cells = updated)
            updatedUndoStack = state.undoStack.filterNot { touchesLocked(it, newLockedIndices) }
        } else {
            // Find an unlocked cell holding the desired kind.
            // Prefer a cell that is NOT already visually solved to minimize disruption.
            val donorIndex = findDonorCell(state.board, target, state.lockedIndices, fixIndex, desiredTile.kind)
                ?: return ActionResult.Ignored(state, IgnoreReason.INVALID_INDEX)

            val swapped = state.board.withSwappedTiles(fixIndex, donorIndex)
            val updated = swapped.cells.toMutableList()
            updated[fixIndex] = updated[fixIndex].withRotation(desiredTile.normalizedRotation)
            nextBoard = swapped.copy(cells = updated)
            updatedUndoStack = state.undoStack
                .map { remapSwapIndices(it, fixIndex, donorIndex) }
                .filterNot { touchesLocked(it, newLockedIndices) }
        }

        return ActionResult.Updated(
            state.copy(
                board = nextBoard,
                lockedIndices = newLockedIndices,
                hintsAvailable = state.hintsAvailable - 1,
                hintsUsedThisLevel = state.hintsUsedThisLevel + 1,
                undoStack = updatedUndoStack,
            )
        )
    }

    private fun touchesLocked(move: Move, lockedIndices: Set<Int>): Boolean = when (move) {
        is Move.Rotate -> move.index in lockedIndices
        is Move.Swap -> move.indexA in lockedIndices || move.indexB in lockedIndices
    }

    private fun remapSwapIndices(move: Move, indexA: Int, indexB: Int): Move {
        fun remap(i: Int): Int = when (i) {
            indexA -> indexB
            indexB -> indexA
            else -> i
        }
        return when (move) {
            is Move.Rotate -> Move.Rotate(remap(move.index))
            is Move.Swap -> Move.Swap(remap(move.indexA), remap(move.indexB))
        }
    }

    private fun findDonorCell(
        board: Board,
        target: Board,
        lockedIndices: Set<Int>,
        fixIndex: Int,
        desiredKind: com.zellige.core.model.TileKind,
    ): Int? {
        val candidates = board.cells.indices.filter { idx ->
            idx != fixIndex &&
                idx !in lockedIndices &&
                board.cells[idx].kind == desiredKind
        }
        if (candidates.isEmpty()) return null
        // Prefer a donor whose own cell currently does NOT match target kind
        return candidates.firstOrNull { idx -> board.cells[idx].kind != target.cells[idx].kind }
            ?: candidates.firstOrNull { idx -> !board.cells[idx].matchesVisually(target.cells[idx]) }
            ?: candidates.first()
    }

    private fun applyInverse(board: Board, move: Move): Board = when (move) {
        is Move.Rotate -> {
            val updated = board.cells.toMutableList()
            val cur = updated[move.index]
            updated[move.index] = cur.withRotation(cur.normalizedRotation - 1)
            board.copy(cells = updated)
        }
        is Move.Swap -> board.withSwappedTiles(move.indexA, move.indexB)
    }
}
