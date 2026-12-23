package com.zellige.core

import com.zellige.core.engine.BoardEngine
import com.zellige.core.levels.DailyPuzzle
import com.zellige.core.levels.LevelCatalog
import com.zellige.core.model.ActionResult
import com.zellige.core.model.Move
import com.zellige.core.model.Puzzle
import com.zellige.core.scoring.PuzzleSolver
import com.zellige.core.scoring.StarRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LevelGeneratorAndSolverTest {

    @Test
    fun generationIsDeterministicForSameLevelAndDailyDate() {
        val level1a = LevelCatalog.generateLevel(1)
        val level1b = LevelCatalog.generateLevel(1)
        assertEquals(level1a, level1b)

        val date = LocalDate.of(2026, 12, 23)
        val dailyA = DailyPuzzle.generate(date)
        val dailyB = DailyPuzzle.generate(date)
        assertEquals(dailyA, dailyB)
    }

    @Test
    fun adjacentLevelsAndDatesProduceDistinctPuzzles() {
        val level1 = LevelCatalog.generateLevel(1)
        val level2 = LevelCatalog.generateLevel(2)
        assertNotEquals(level1.initialBoard, level2.initialBoard)

        val day1 = DailyPuzzle.generate(LocalDate.of(2026, 12, 23))
        val day2 = DailyPuzzle.generate(LocalDate.of(2026, 12, 24))
        assertNotEquals(day1.config.seed, day2.config.seed)
        assertNotEquals(day1.target, day2.target)
    }

    @Test
    fun levelCurveMatchesBoardSizesAndSwapProgression() {
        for (n in 1..LevelCatalog.TOTAL_LEVELS) {
            val cfg = LevelCatalog.configForLevel(n)
            when (n) {
                in 1..10 -> {
                    assertEquals("Level $n size", 3, cfg.size)
                    assertFalse("Level $n swaps disabled", cfg.swapsEnabled)
                    assertTrue("Level $n should use connected 3x3 composition", cfg.compositionId != null)
                }
                in 11..20 -> {
                    assertEquals("Level $n size", 3, cfg.size)
                    assertTrue("Level $n swaps enabled", cfg.swapsEnabled)
                    assertTrue("Level $n should use connected 3x3 composition", cfg.compositionId != null)
                }
                in 21..35 -> {
                    assertEquals("Level $n size", 4, cfg.size)
                    assertTrue("Level $n swaps enabled", cfg.swapsEnabled)
                    assertEquals("Level $n keeps procedural tiles until 4x4 art", null, cfg.compositionId)
                }
                in 36..50 -> {
                    assertEquals("Level $n size", 5, cfg.size)
                    assertTrue("Level $n swaps enabled", cfg.swapsEnabled)
                    assertEquals("Level $n keeps procedural tiles until 5x5 art", null, cfg.compositionId)
                }
            }
        }
    }

    @Test
    fun level1HasOneWrongTileAndLevel2HasTwoWrongTiles() {
        val level1 = LevelCatalog.generateLevel(1)
        val level2 = LevelCatalog.generateLevel(2)
        assertEquals(1, level1.initialBoard.mismatchedIndices(level1.target).size)
        assertEquals(2, level2.initialBoard.mismatchedIndices(level2.target).size)
        assertTrue(level1.target.cells[4].kind.symmetryPeriod == 1)
    }

    @Test
    fun all50LevelsRejectSolvedBoardsAndAreSolvableWithinPar() {
        for (n in 1..LevelCatalog.TOTAL_LEVELS) {
            val puzzle = LevelCatalog.generateLevel(n)
            verifyPuzzleAndSolveWithinPar(puzzle, label = "Level $n")
        }
    }

    @Test
    fun multipleDailyPuzzlesAreValidAndSolvableWithinPar() {
        val dates = listOf(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 1, 2),
            LocalDate.of(2026, 2, 28),
            LocalDate.of(2026, 3, 1),
            LocalDate.of(2026, 6, 15),
            LocalDate.of(2026, 12, 23),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2028, 2, 29), // leap day
            LocalDate.of(2028, 3, 1),
        )
        for (date in dates) {
            val puzzle = DailyPuzzle.generate(date)
            assertTrue(puzzle.config.isDaily)
            assertEquals(DailyPuzzle.dateKey(date), puzzle.config.dailyDateKey)
            verifyPuzzleAndSolveWithinPar(puzzle, label = "Daily ${DailyPuzzle.dateKey(date)}")
        }
    }

    private fun verifyPuzzleAndSolveWithinPar(puzzle: Puzzle, label: String) {
        val cfg = puzzle.config

        // Never start solved or too close to solved.
        assertFalse("$label must not start solved", puzzle.initialBoard.isVisuallyEqualTo(puzzle.target))
        val mismatched = puzzle.initialBoard.mismatchedIndices(puzzle.target).size
        assertTrue(
            "$label mismatched=$mismatched < min=${cfg.minMismatchedTiles}",
            mismatched >= cfg.minMismatchedTiles,
        )
        assertTrue(
            "$label parMoves=${puzzle.parMoves} < minOptimal=${cfg.minOptimalMoves}",
            puzzle.parMoves >= cfg.minOptimalMoves,
        )

        // Swap levels should actually require at least one swap.
        if (cfg.swapsEnabled && cfg.swapScrambleCount > 0) {
            val kindMismatches = puzzle.target.cells.indices.count { i ->
                puzzle.initialBoard.cells[i].kind != puzzle.target.cells[i].kind
            }
            assertTrue("$label should have at least 2 kind mismatches", kindMismatches >= 2)
        }

        // Solve constructively and replay every move through BoardEngine.
        val solution = PuzzleSolver.solve(puzzle.initialBoard, puzzle.target, cfg.swapsEnabled)
        var state = BoardEngine.startSession(puzzle)
        for (move in solution.moves) {
            val result = when (move) {
                is Move.Rotate -> BoardEngine.rotateTile(state, move.index)
                is Move.Swap -> BoardEngine.swapTiles(state, move.indexA, move.indexB)
            }
            assertTrue("$label move $move should apply cleanly", result is ActionResult.Updated)
            state = (result as ActionResult.Updated).state
        }

        assertTrue("$label must be solved after replaying solution", state.isSolved)
        assertTrue(
            "$label moves=${state.moves} must be <= par=${puzzle.parMoves}",
            state.moves <= puzzle.parMoves,
        )
        assertEquals(
            "$label must earn 3 stars when solved at par without hints",
            3,
            StarRating.calculate(state.moves, puzzle.parMoves, state.usedHint),
        )
    }
}
