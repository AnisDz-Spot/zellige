package com.zellige

import com.zellige.ui.vm.GameViewModel
import com.zellige.ui.vm.TutorialHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameViewModelTest {

    @Test
    fun debugLevelsLoadExpectedSizesAndSwapFlag() {
        val vm = GameViewModel(initialLevel = 1)
        assertEquals(listOf(1, 11, 21, 36), GameViewModel.DEBUG_LEVELS)

        assertEquals(1, vm.uiState.value.levelNumber)
        assertEquals(3, vm.uiState.value.boardSize)
        assertFalse(vm.uiState.value.swapsEnabled)
        assertEquals(3, vm.uiState.value.hintsAvailable)

        vm.loadLevel(11)
        assertEquals(11, vm.uiState.value.levelNumber)
        assertEquals(3, vm.uiState.value.boardSize)
        assertTrue(vm.uiState.value.swapsEnabled)

        vm.loadLevel(21)
        assertEquals(21, vm.uiState.value.levelNumber)
        assertEquals(4, vm.uiState.value.boardSize)
        assertTrue(vm.uiState.value.swapsEnabled)

        vm.loadLevel(36)
        assertEquals(36, vm.uiState.value.levelNumber)
        assertEquals(5, vm.uiState.value.boardSize)
        assertTrue(vm.uiState.value.swapsEnabled)
    }

    @Test
    fun clockwiseRotationStepsAlwaysAdvanceForward() {
        val vm = GameViewModel(initialLevel = 1)
        // Pick the non-fixed wrong tile so tapping actually rotates it.
        val wrongIndex = vm.uiState.value.session.board
            .mismatchedIndices(vm.uiState.value.session.puzzle.target)
            .first()
        val startStep = vm.uiState.value.visualRotationSteps[wrongIndex]

        // Rotate 1 step; on level 1 wait — it may solve on 1..3 steps, so test on level 21 (4x4).
        vm.loadLevel(21)
        val cell0 = (0 until 16).first { !vm.uiState.value.session.isFixedSymmetric(it) }
        val step0 = vm.uiState.value.visualRotationSteps[cell0]
        repeat(5) {
            vm.onTileTapped(cell0)
        }
        assertEquals(step0 + 5, vm.uiState.value.visualRotationSteps[cell0])
        assertEquals(5, vm.uiState.value.moves)

        vm.undo()
        assertEquals(step0 + 4, vm.uiState.value.visualRotationSteps[cell0])
        assertEquals(4, vm.uiState.value.moves)
        assertTrue(startStep >= 0 && wrongIndex >= 0)
    }

    @Test
    fun fixedSymmetricCenterTileIgnoresTaps() {
        val vm = GameViewModel(initialLevel = 1)
        // Center cell (index 4) of every 3x3 composition is 4-fold symmetric.
        assertTrue(vm.uiState.value.session.isFixedSymmetric(4))
        val movesBefore = vm.uiState.value.moves
        val angleBefore = vm.uiState.value.visualRotationSteps[4]

        vm.onTileTapped(4)
        assertEquals(movesBefore, vm.uiState.value.moves)
        assertEquals(angleBefore, vm.uiState.value.visualRotationSteps[4])
    }

    @Test
    fun level1TutorialPointsAtWrongTileAndHidesAfterRotate() {
        val vm = GameViewModel(initialLevel = 1)
        val tutorial = vm.uiState.value.activeTutorial
        assertTrue("Expected TapToRotate tutorial on level 1", tutorial is TutorialHint.TapToRotate)
        val targetIndex = (tutorial as TutorialHint.TapToRotate).targetIndex
        val mismatched = vm.uiState.value.session.board.mismatchedIndices(vm.uiState.value.session.puzzle.target)
        assertEquals(listOf(targetIndex), mismatched)
        assertFalse(vm.uiState.value.session.isFixedSymmetric(targetIndex))

        vm.onTileTapped(targetIndex)
        assertNull("Tutorial should hide after first rotation", vm.uiState.value.activeTutorial)
    }

    @Test
    fun level11DragTutorialPointsFromWrongTileAndHidesAfterSwap() {
        val vm = GameViewModel(initialLevel = 11)
        val tutorial = vm.uiState.value.activeTutorial
        assertTrue("Expected DragToSwap tutorial on level 11", tutorial is TutorialHint.DragToSwap)
        val drag = tutorial as TutorialHint.DragToSwap
        val board = vm.uiState.value.session.board
        val target = vm.uiState.value.session.puzzle.target
        assertTrue(board.cells[drag.fromIndex].kind != target.cells[drag.fromIndex].kind)
        assertEquals(board.cells[drag.fromIndex].kind, target.cells[drag.toIndex].kind)

        vm.onSwapTiles(drag.fromIndex, drag.toIndex)
        assertEquals(1, vm.uiState.value.moves)
        assertNull("Drag tutorial should hide after first swap", vm.uiState.value.activeTutorial)
    }

    @Test
    fun hintPreservesBalanceAcrossLevelSwitchAndCapStaysAfterRestart() {
        // Use level 2 (2 wrong tiles) so one hint doesn't solve the puzzle immediately.
        val vm = GameViewModel(initialLevel = 2)
        vm.useHint()
        assertEquals(2, vm.uiState.value.hintsAvailable)
        assertTrue(vm.uiState.value.usedHint)
        assertEquals(2, vm.uiState.value.projectedStars)

        vm.restart()
        assertEquals(2, vm.uiState.value.hintsAvailable)
        assertTrue(vm.uiState.value.usedHint)
        assertEquals(2, vm.uiState.value.projectedStars)

        vm.loadLevel(11)
        assertEquals(2, vm.uiState.value.hintsAvailable)
        assertFalse(vm.uiState.value.usedHint)
    }

    @Test
    fun dragToSwapWorksOnLevel11AndDisabledBeforeLevel11() {
        val vm = GameViewModel(initialLevel = 1)
        val before0 = vm.uiState.value.session.board.cells[0]
        vm.onSwapTiles(0, 1)
        assertEquals(0, vm.uiState.value.moves)
        assertEquals(before0, vm.uiState.value.session.board.cells[0])

        vm.loadLevel(11)
        val tile0Before = vm.uiState.value.session.board.cells[0]
        val tile1Before = vm.uiState.value.session.board.cells[1]
        vm.onSwapTiles(0, 1)
        assertEquals(tile1Before, vm.uiState.value.session.board.cells[0])
        assertEquals(tile0Before, vm.uiState.value.session.board.cells[1])
        assertEquals(1, vm.uiState.value.moves)
    }
}
