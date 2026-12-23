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

data class GameUiState(
    val session: GameSessionState,
    /**
     * Cumulative clockwise 90-degree step counts per cell so animations always
     * turn forward clockwise (270° -> 360° instead of snapping backwards to 0°).
     */
    val visualRotationSteps: List<Int>,
    /** Monotonic counter used to reset tile animations on restart / level load. */
    val boardGeneration: Int = 0,
    val isSwapMode: Boolean = false,
    val selectedSwapIndex: Int? = null,
    val earnedStars: Int = 0,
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

    fun toggleSwapMode() {
        val current = _uiState.value
        if (!current.swapsEnabled || current.isSolved) return
        _uiState.value = current.copy(
            isSwapMode = !current.isSwapMode,
            selectedSwapIndex = null,
        )
    }

    fun onTileTapped(index: Int) {
        val current = _uiState.value
        if (current.isSolved) return
        if (index in current.session.lockedIndices) return

        if (current.isSwapMode && current.swapsEnabled) {
            handleSwapTap(current, index)
        } else {
            handleRotateTap(current, index)
        }
    }

    fun undo() {
        val current = _uiState.value
        val previousUndoStack = current.session.undoStack
        val result = BoardEngine.undo(current.session)
        if (result !is ActionResult.Updated) return

        // Identify which move was reverted by comparing undo stack length.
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
            selectedSwapIndex = null,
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
            isSwapMode = false,
            selectedSwapIndex = null,
            earnedStars = 0,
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

        // Keep animation angles aligned with the board after a hint (including swap hints).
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
            selectedSwapIndex = null,
            earnedStars = computeEarnedStars(afterSession),
        )
    }

    private fun handleRotateTap(current: GameUiState, index: Int) {
        val result = BoardEngine.rotateTile(current.session, index)
        if (result !is ActionResult.Updated) return

        val updatedAngles = current.visualRotationSteps.toMutableList()
        updatedAngles[index] = updatedAngles[index] + 1

        _uiState.value = current.copy(
            session = result.state,
            visualRotationSteps = updatedAngles,
            selectedSwapIndex = null,
            earnedStars = computeEarnedStars(result.state),
        )
    }

    private fun handleSwapTap(current: GameUiState, index: Int) {
        val selected = current.selectedSwapIndex
        if (selected == null) {
            _uiState.value = current.copy(selectedSwapIndex = index)
            return
        }
        if (selected == index) {
            _uiState.value = current.copy(selectedSwapIndex = null)
            return
        }

        val result = BoardEngine.swapTiles(current.session, selected, index)
        if (result !is ActionResult.Updated) {
            _uiState.value = current.copy(selectedSwapIndex = null)
            return
        }

        val updatedAngles = current.visualRotationSteps.toMutableList()
        val after = result.state.board
        updatedAngles[selected] = nearestAngleStep(
            updatedAngles[selected],
            after.cells[selected].normalizedRotation,
        )
        updatedAngles[index] = nearestAngleStep(
            updatedAngles[index],
            after.cells[index].normalizedRotation,
        )

        _uiState.value = current.copy(
            session = result.state,
            visualRotationSteps = updatedAngles,
            selectedSwapIndex = null,
            earnedStars = computeEarnedStars(result.state),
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
