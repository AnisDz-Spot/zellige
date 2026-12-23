package com.zellige.core.model

/**
 * Configuration describing a level or daily puzzle to generate.
 */
data class LevelConfig(
    val number: Int,
    val size: Int,
    val swapsEnabled: Boolean,
    val seed: Long,
    val distinctKindsTarget: Int,
    val rotationScrambleMin: Int,
    val rotationScrambleMax: Int,
    val swapScrambleCount: Int,
    val minMismatchedTiles: Int,
    val minOptimalMoves: Int,
    val isDaily: Boolean = false,
    val dailyDateKey: String? = null,
    /** When non-null, generates a connected 3x3 composition puzzle instead of random motifs. */
    val compositionId: CompositionId? = null,
) {
    init {
        require(size in 3..5) { "Supported board sizes are 3, 4, 5; got $size" }
        require(distinctKindsTarget >= 2) { "Need at least 2 distinct tile kinds" }
        require(minMismatchedTiles >= 1) { "At least 1 tile must differ from target" }
        require(minOptimalMoves >= 1) { "Minimum optimal moves must be >= 1" }
        if (!swapsEnabled) {
            require(swapScrambleCount == 0) { "Swap scramble count must be 0 when swaps disabled" }
        }
        if (compositionId != null) {
            require(size == 3) { "CompositionId currently supports 3x3 boards only; got ${size}x$size" }
        }
    }
}

/**
 * A generated, verified solvable puzzle.
 * [parMoves] is computed by the exact/constructive solver and guaranteed achievable.
 */
data class Puzzle(
    val config: LevelConfig,
    val target: Board,
    val initialBoard: Board,
    val parMoves: Int,
) {
    init {
        require(target.size == config.size && initialBoard.size == config.size) {
            "Puzzle boards must match level config size ${config.size}"
        }
        require(!initialBoard.isVisuallyEqualTo(target)) {
            "Puzzle must not start already solved"
        }
        require(parMoves >= 1) { "parMoves must be >= 1" }
    }
}

/**
 * Player move that can be recorded and undone.
 * Note: Hints are intentionally not modeled as undoable [Move]s.
 */
sealed interface Move {
    data class Rotate(val index: Int) : Move
    data class Swap(val indexA: Int, val indexB: Int) : Move
}

/**
 * Outcome of applying an action to a [GameSessionState].
 */
sealed interface ActionResult {
    data class Updated(val state: GameSessionState) : ActionResult
    data class Ignored(val state: GameSessionState, val reason: IgnoreReason) : ActionResult
}

enum class IgnoreReason {
    ALREADY_SOLVED,
    TILE_LOCKED,
    SWAPS_DISABLED,
    SAME_TILE,
    NOTHING_TO_UNDO,
    NO_HINTS_AVAILABLE,
    INVALID_INDEX,
}

/**
 * Immutable state for an active play session.
 */
data class GameSessionState(
    val puzzle: Puzzle,
    val board: Board,
    val lockedIndices: Set<Int> = emptySet(),
    val moves: Int = 0,
    val hintsAvailable: Int = INITIAL_FREE_HINTS,
    val hintsUsedThisLevel: Int = 0,
    val undoStack: List<Move> = emptyList(),
) {
    val isSolved: Boolean
        get() = board.isVisuallyEqualTo(puzzle.target)

    val canUndo: Boolean
        get() = undoStack.isNotEmpty() && !isSolved

    val usedHint: Boolean
        get() = hintsUsedThisLevel > 0

    val canUseHint: Boolean
        get() = hintsAvailable > 0 && !isSolved && board.mismatchedIndices(puzzle.target).isNotEmpty()

    /**
     * Returns true when a tile is 4-fold symmetric and therefore never needs rotating
     * (shown with a subtle fixed marker so players know tapping won't spin it).
     */
    fun isFixedSymmetric(index: Int): Boolean =
        index in board.cells.indices && board.cells[index].kind.symmetryPeriod == 1

    companion object {
        const val INITIAL_FREE_HINTS = 3
    }
}
