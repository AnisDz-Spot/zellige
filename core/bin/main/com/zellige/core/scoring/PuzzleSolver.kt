package com.zellige.core.scoring

import com.zellige.core.model.Board
import com.zellige.core.model.Move
import com.zellige.core.model.TileState

/**
 * Concrete solution produced by [PuzzleSolver].
 * Replaying [moves] on the initial board is guaranteed to yield a board
 * visually identical to the target board.
 */
data class Solution(
    val moves: List<Move>,
) {
    val moveCount: Int
        get() = moves.size
}

/**
 * Constructive solver that counts clockwise 90-degree rotations and tile swaps,
 * respecting rotational symmetry and duplicate identical tiles.
 *
 * For rotation-only boards, the returned move count is mathematically optimal.
 * For swap-enabled boards, it uses greedy 2-cycle closure followed by same-kind
 * swap optimization to produce a tight, guaranteed-achievable par.
 */
object PuzzleSolver {

    fun solve(initial: Board, target: Board, swapsEnabled: Boolean): Solution {
        require(initial.size == target.size) { "Board sizes must match" }

        val working = initial.cells.toMutableList()
        val moves = mutableListOf<Move>()

        if (swapsEnabled) {
            // Phase 1: Fix cells whose TileKind does not match target[i].kind.
            // First close direct 2-cycles (A wants B, B wants A) in 1 swap each.
            closeDirectTwoCycles(working, target, moves)

            // Then resolve remaining mismatched kinds (preferring swaps that put 2 tiles right).
            resolveRemainingKinds(working, target, moves)

            // Phase 2: Same-kind swap optimization — if two tiles share the same kind,
            // swapping them costs 1 move and may save multiple clockwise rotations.
            optimizeSameKindSwaps(working, target, moves)
        }

        // Phase 3: Rotate each cell clockwise the minimum number of times to match visually.
        for (i in working.indices) {
            val steps = working[i].clockwiseStepsToMatch(target.cells[i])
                ?: error("TileKind mismatch at cell $i after swap phase (swapsEnabled=$swapsEnabled)")
            repeat(steps) {
                working[i] = working[i].rotatedClockwise()
                moves.add(Move.Rotate(i))
            }
        }

        return Solution(moves)
    }

    private fun closeDirectTwoCycles(
        working: MutableList<TileState>,
        target: Board,
        moves: MutableList<Move>,
    ) {
        var found = true
        while (found) {
            found = false
            for (i in working.indices) {
                if (working[i].kind == target.cells[i].kind) continue
                val partner = (i + 1 until working.size).firstOrNull { j ->
                    working[j].kind == target.cells[i].kind &&
                        working[i].kind == target.cells[j].kind
                }
                if (partner != null) {
                    swapInPlace(working, i, partner)
                    moves.add(Move.Swap(i, partner))
                    found = true
                    break
                }
            }
        }
    }

    private fun resolveRemainingKinds(
        working: MutableList<TileState>,
        target: Board,
        moves: MutableList<Move>,
    ) {
        for (i in working.indices) {
            val desiredKind = target.cells[i].kind
            if (working[i].kind == desiredKind) continue

            // Prefer a misplaced donor that also wants working[i].kind (closes a 2-cycle).
            val candidates = working.indices.filter { j ->
                j != i &&
                    working[j].kind == desiredKind &&
                    working[j].kind != target.cells[j].kind
            }
            require(candidates.isNotEmpty()) {
                "Board tile kinds are not a permutation of target tile kinds at cell $i"
            }

            val bestDonor = candidates.firstOrNull { j ->
                target.cells[j].kind == working[i].kind
            } ?: candidates.first()

            swapInPlace(working, i, bestDonor)
            moves.add(Move.Swap(i, bestDonor))
        }
    }

    private fun optimizeSameKindSwaps(
        working: MutableList<TileState>,
        target: Board,
        moves: MutableList<Move>,
    ) {
        // Bounded to avoid degenerate loops; every accepted swap strictly lowers total cost.
        repeat(working.size * working.size) {
            var bestPair: Pair<Int, Int>? = null
            var bestSaving = 0

            for (i in working.indices) {
                for (j in i + 1 until working.size) {
                    if (working[i].kind != working[j].kind) continue
                    val currentCost =
                        (working[i].clockwiseStepsToMatch(target.cells[i]) ?: 0) +
                            (working[j].clockwiseStepsToMatch(target.cells[j]) ?: 0)
                    val swappedCost =
                        (working[j].clockwiseStepsToMatch(target.cells[i]) ?: 0) +
                            (working[i].clockwiseStepsToMatch(target.cells[j]) ?: 0) + 1
                    val saving = currentCost - swappedCost
                    if (saving > bestSaving) {
                        bestSaving = saving
                        bestPair = i to j
                    }
                }
            }

            val pair = bestPair ?: return
            swapInPlace(working, pair.first, pair.second)
            moves.add(Move.Swap(pair.first, pair.second))
        }
    }

    private fun swapInPlace(cells: MutableList<TileState>, a: Int, b: Int) {
        val temp = cells[a]
        cells[a] = cells[b]
        cells[b] = temp
    }
}
