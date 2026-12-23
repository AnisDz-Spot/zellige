package com.zellige.ui.vm

import androidx.lifecycle.ViewModel
import com.zellige.core.engine.BoardEngine
import com.zellige.core.levels.LevelCatalog
import com.zellige.core.model.ActionResult
import com.zellige.core.model.GameSessionState
import com.zellige.core.model.Move
import com.zellige.core.scoring.StarRating
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface TutorialHint {
    /** Level 1: animated tap finger pointing directly at a wrong tile. */
    data class TapToRotate(val targetIndex: Int) : TutorialHint

    /** Level 11: animated drag finger gliding from a misplaced tile to its matching slot. */
    data class DragToSwap(val fromIndex: Int, val toIndex: Int) : TutorialHint
}

data class GameUiState(
    val session: GameSessionState,
    /**
     * Cumulative clockwise 90-degree step counts per cell so animations always
     * turn forward clockwise (270° -> 360° instead of snapping backwards to 0°).
     */
    val visualRotationSteps: List<Int>,
    /** Monotonic counter used to reset tile animations on restart / level load. */
    val boardGeneration: Int = 0,
    val earnedStars: Int = 0,
    val hasRotatedThisLevel: Boolean = false,
    val hasSwappedThisLevel: Boolean = false,
) {
    val levelNumber: Int get() = session.puzzle.config.number
    val boardSize: Int get() = session.puzzle.config.size
    val swapsEnabled: Boolean get() = session.puzzle.config.swapsEnabled
    val parMoves: Int get() = session.puzzle.parMoves
    val moves: Int get() = session.moves
    val isSolved: Boolean get() = session.isSolved
    val canUndo: Boolean get() = session.canUndo
    val canUseHint: Boolean get() = session.canUseHint
    val hintsAvailable: Int get() = session.hintsAvailable
    val usedHint: Boolean get() = session.usedHint

    /** Live preview of how many stars the player would earn if finishing right now. */
    val projectedStars: Int
        get() = StarRating.calculate(
            moves = session.moves,
            parMoves = session.puzzle.parMoves,
            usedHint = session.usedHint,
        )

    /**
     * Active tutorial cue pointing strictly at a wrong tile.
     * - Level 1: TapToRotate until the player rotates once or solves the board.
     * - Level 11: DragToSwap until the player swaps once or solves the board.
     */
    val activeTutorial: TutorialHint?
        get() {
            if (isSolved) return null
            val target = session.puzzle.target
            val board = session.board
            return when {
                levelNumber == 1 && !hasRotatedThisLevel -> {
                    val wrongIdx = board.mismatchedIndices(target)
                        .firstOrNull { !session.isFixedSymmetric(it) && it !in session.lockedIndices }
                    wrongIdx?.let { TutorialHint.TapToRotate(it) }
                }
                levelNumber == LevelCatalog.FIRST_SWAP_LEVEL && !hasSwappedThisLevel -> {
                    val fromIdx = board.cells.indices.firstOrNull { idx ->
                        idx !in session.lockedIndices &&
                            board.cells[idx].kind != target.cells[idx].kind
                    }
                    if (fromIdx != null) {
                        val toIdx = target.cells.indices.firstOrNull { idx ->
                            idx != fromIdx &&
                                idx !in session.lockedIndices &&
                                target.cells[idx].kind == board.cells[fromIdx].kind &&
                                board.cells[idx].kind != target.cells[idx].kind
                        } ?: target.cells.indices.firstOrNull { idx ->
                            idx != fromIdx &&
                                idx !in session.lockedIndices &&
                                target.cells[idx].kind == board.cells[fromIdx].kind
                        }
                        if (toIdx != null) TutorialHint.DragToSwap(fromIdx, toIdx) else null
                    } else {
                        null
                    }
                }
                else -> null
            }
        }
}

class GameViewModel(
    initialLevel: Int = 1,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        createInitialUiState(
            levelNumber = initialLevel,
            hintsAvailable = GameSessionState.INITIAL_FREE_HINTS,
            generation = 0,
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    fun loadLevel(levelNumber: Int) {
        val current = _uiState.value
        _uiState.value = createInitialUiState(
            levelNumber = levelNumber,
            hintsAvailable = current.session.hintsAvailable,
            generation = current.boardGeneration + 1,
        )
    }

    /**
     * Tapping a tile rotates it 90° clockwise.
     * 4-fold symmetric tiles (fixed marker) ignore taps so the player never wastes a move.
     */
    fun onTileTapped(index: Int) {
        val current = _uiState.value
        if (current.isSolved) return
        if (index !in current.session.board.cells.indices) return
        if (index in current.session.lockedIndices) return
        if (current.session.isFixedSymmetric(index)) return

        val result = BoardEngine.rotateTile(current.session, index)
        if (result !is ActionResult.Updated) return

        val updatedAngles = current.visualRotationSteps.toMutableList()
        updatedAngles[index] = updatedAngles[index] + 1

        _uiState.value = current.copy(
            session = result.state,
            visualRotationSteps = updatedAngles,
            earnedStars = computeEarnedStars(result.state),
            hasRotatedThisLevel = true,
        )
    }

    /**
     * Dragging one unlocked tile onto another unlocked tile swaps them (levels 11+).
     */
    fun onSwapTiles(fromIndex: Int, toIndex: Int) {
        val current = _uiState.value
        if (current.isSolved || !current.swapsEnabled) return
        if (fromIndex == toIndex) return

        val result = BoardEngine.swapTiles(current.session, fromIndex, toIndex)
        if (result !is ActionResult.Updated) return

        val updatedAngles = current.visualRotationSteps.toMutableList()
        val after = result.state.board
        updatedAngles[fromIndex] = nearestAngleStep(
            updatedAngles[fromIndex],
            after.cells[fromIndex].normalizedRotation,
        )
        updatedAngles[toIndex] = nearestAngleStep(
            updatedAngles[toIndex],
            after.cells[toIndex].normalizedRotation,
        )

        _uiState.value = current.copy(
            session = result.state,
            visualRotationSteps = updatedAngles,
            earnedStars = computeEarnedStars(result.state),
            hasSwappedThisLevel = true,
        )
    }

    fun undo() {
        val current = _uiState.value
        val previousUndoStack = current.session.undoStack
        val result = BoardEngine.undo(current.session)
        if (result !is ActionResult.Updated) return

        val undoneIndex = result.state.undoStack.size
        val undoneMove = previousUndoStack.getOrNull(undoneIndex)
        val updatedAngles = current.visualRotationSteps.toMutableList()

        when (undoneMove) {
            is Move.Rotate -> {
                if (undoneMove.index in updatedAngles.indices) {
                    updatedAngles[undoneMove.index] = updatedAngles[undoneMove.index] - 1
                }
            }
            is Move.Swap -> {
                val after = result.state.board
                if (undoneMove.indexA in updatedAngles.indices) {
                    updatedAngles[undoneMove.indexA] = nearestAngleStep(
                        updatedAngles[undoneMove.indexA],
                        after.cells[undoneMove.indexA].normalizedRotation,
                    )
                }
                if (undoneMove.indexB in updatedAngles.indices) {
                    updatedAngles[undoneMove.indexB] = nearestAngleStep(
                        updatedAngles[undoneMove.indexB],
                        after.cells[undoneMove.indexB].normalizedRotation,
                    )
                }
            }
            null -> Unit
        }

        _uiState.value = current.copy(
            session = result.state,
            visualRotationSteps = updatedAngles,
            earnedStars = computeEarnedStars(result.state),
        )
    }

    fun restart() {
        val current = _uiState.value
        val restarted = BoardEngine.restart(current.session)
        _uiState.value = current.copy(
            session = restarted,
            visualRotationSteps = restarted.board.cells.map { it.normalizedRotation },
            boardGeneration = current.boardGeneration + 1,
            earnedStars = 0,
            hasRotatedThisLevel = false,
            hasSwappedThisLevel = false,
        )
    }

    fun useHint() {
        val current = _uiState.value
        val beforeBoard = current.session.board
        val beforeLocked = current.session.lockedIndices
        val result = BoardEngine.useHint(current.session)
        if (result !is ActionResult.Updated) return

        val afterSession = result.state
        val newLocked = (afterSession.lockedIndices - beforeLocked).firstOrNull()
        val updatedAngles = current.visualRotationSteps.toMutableList()

        for (i in afterSession.board.cells.indices) {
            val afterTile = afterSession.board.cells[i]
            val beforeTile = beforeBoard.cells[i]
            if (i == newLocked) {
                val curMod = ((updatedAngles[i] % 4) + 4) % 4
                val delta = (afterTile.normalizedRotation - curMod + 4) % 4
                updatedAngles[i] = updatedAngles[i] + delta
            } else if (afterTile.kind != beforeTile.kind || afterTile.normalizedRotation != beforeTile.normalizedRotation) {
                updatedAngles[i] = nearestAngleStep(updatedAngles[i], afterTile.normalizedRotation)
            }
        }

        _uiState.value = current.copy(
            session = afterSession,
            visualRotationSteps = updatedAngles,
            earnedStars = computeEarnedStars(afterSession),
        )
    }

    private fun nearestAngleStep(currentStep: Int, targetNormalized: Int): Int {
        val curMod = ((currentStep % 4) + 4) % 4
        var delta = targetNormalized - curMod
        if (delta > 2) delta -= 4
        if (delta < -2) delta += 4
        return currentStep + delta
    }

    private fun computeEarnedStars(session: GameSessionState): Int =
        if (session.isSolved) {
            StarRating.calculate(
                moves = session.moves,
                parMoves = session.puzzle.parMoves,
                usedHint = session.usedHint,
            )
        } else {
            0
        }

    companion object {
        val DEBUG_LEVELS = listOf(1, 11, 21, 36)

        private fun createInitialUiState(
            levelNumber: Int,
            hintsAvailable: Int,
            generation: Int,
        ): GameUiState {
            val puzzle = LevelCatalog.generateLevel(levelNumber)
            val session = BoardEngine.startSession(puzzle, hintsAvailable = hintsAvailable)
            return GameUiState(
                session = session,
                visualRotationSteps = session.board.cells.map { it.normalizedRotation },
                boardGeneration = generation,
            )
        }
    }
}
