package com.zellige

import com.zellige.ui.vm.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        val startStep = vm.uiState.value.visualRotationSteps[0]

        repeat(5) {
            vm.onTileTapped(0)
        }
        assertEquals(startStep + 5, vm.uiState.value.visualRotationSteps[0])
        assertEquals(5, vm.uiState.value.moves)

        vm.undo()
        assertEquals(startStep + 4, vm.uiState.value.visualRotationSteps[0])
        assertEquals(4, vm.uiState.value.moves)
    }

    @Test
    fun hintPreservesBalanceAcrossLevelSwitchAndCapStaysAfterRestart() {
        val vm = GameViewModel(initialLevel = 1)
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
    fun swapToggleWorksOnLevel11AndPerformsSwap() {
        val vm = GameViewModel(initialLevel = 11)
        assertFalse(vm.uiState.value.isSwapMode)

        vm.toggleSwapMode()
        assertTrue(vm.uiState.value.isSwapMode)

        val tile0Before = vm.uiState.value.session.board.cells[0]
        val tile1Before = vm.uiState.value.session.board.cells[1]

        vm.onTileTapped(0)
        assertEquals(0, vm.uiState.value.selectedSwapIndex)

        vm.onTileTapped(1)
        assertEquals(null, vm.uiState.value.selectedSwapIndex)
        assertEquals(tile1Before, vm.uiState.value.session.board.cells[0])
        assertEquals(tile0Before, vm.uiState.value.session.board.cells[1])
        assertEquals(1, vm.uiState.value.moves)
    }
}
