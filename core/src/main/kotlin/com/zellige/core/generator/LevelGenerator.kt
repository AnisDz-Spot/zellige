package com.zellige.core.generator

import com.zellige.core.model.Board
import com.zellige.core.model.CompositionId
import com.zellige.core.model.CompositionPiece
import com.zellige.core.model.LevelConfig
import com.zellige.core.model.Puzzle
import com.zellige.core.model.SymmetryPeriod
import com.zellige.core.model.TileKind
import com.zellige.core.model.TileMotif
import com.zellige.core.model.TilePalette
import com.zellige.core.model.TileState
import com.zellige.core.scoring.PuzzleSolver
import kotlin.random.Random

/**
 * Deterministic seeded puzzle generator.
 *
 * Builds a cohesive Maghrebi-style solved pattern, scrambles it using valid
 * swaps (when enabled) and clockwise 90-degree rotations, and rejects any
 * candidate that starts solved or too close to solved.
 */
object LevelGenerator {

    private const val MAX_ATTEMPTS = 250

    /** Curated pool of visually distinct motif + color pairings. */
    private val tilePool: List<TileKind> = buildTilePool()

    fun generate(config: LevelConfig): Puzzle {
        val random = Random(config.seed)
        val cellCount = config.size * config.size

        repeat(MAX_ATTEMPTS) {
            val target = buildTargetBoard(config, random)
            if (!isTargetInteresting(target, config)) return@repeat

            val scrambled = scrambleBoard(target, config, random)
            if (!isScrambleAcceptable(target, scrambled, config)) return@repeat

            val solution = PuzzleSolver.solve(scrambled, target, config.swapsEnabled)
            if (solution.moveCount < config.minOptimalMoves) return@repeat

            return Puzzle(
                config = config,
                target = target,
                initialBoard = scrambled,
                parMoves = solution.moveCount,
            )
        }

        // Guaranteed valid deterministic fallback if strict thresholds were unusually unlucky.
        val fallbackTarget = buildTargetBoard(config, Random(config.seed xor 0x5EEDBEEFL))
        val fallbackScrambled = forceValidScramble(fallbackTarget, config, Random(config.seed xor 0xCAFEBABEL))
        val fallbackSolution = PuzzleSolver.solve(fallbackScrambled, fallbackTarget, config.swapsEnabled)
        check(cellCount > 0 && !fallbackScrambled.isVisuallyEqualTo(fallbackTarget)) {
            "Fallback generator failed to produce unsolved puzzle for level ${config.number}"
        }
        return Puzzle(
            config = config,
            target = fallbackTarget,
            initialBoard = fallbackScrambled,
            parMoves = fallbackSolution.moveCount,
        )
    }

    private fun buildTargetBoard(config: LevelConfig, random: Random): Board {
        config.compositionId?.let { return buildCompositionTarget(it) }

        val size = config.size
        val pickedKinds = pickKindsForLevel(config, random)
        val cells = MutableList(size * size) {
            TileState(pickedKinds[0], 0)
        }

        val useSymmetricLayout = random.nextFloat() < 0.7f
        if (useSymmetricLayout) {
            // Fill one quadrant and mirror motifs/rotations for an authentic medallion look.
            val halfRows = (size + 1) / 2
            val halfCols = (size + 1) / 2
            for (r in 0 until halfRows) {
                for (c in 0 until halfCols) {
                    val kind = pickedKinds[random.nextInt(pickedKinds.size)]
                    val baseRot = random.nextInt(4)
                    val mirrorPositions = listOf(
                        Pair(r, c) to baseRot,
                        Pair(r, size - 1 - c) to (baseRot + 1) % 4,
                        Pair(size - 1 - r, size - 1 - c) to (baseRot + 2) % 4,
                        Pair(size - 1 - r, c) to (baseRot + 3) % 4,
                    )
                    for ((pos, rot) in mirrorPositions) {
                        cells[pos.first * size + pos.second] = TileState(kind, rot)
                    }
                }
            }
        } else {
            for (i in cells.indices) {
                val kind = pickedKinds[random.nextInt(pickedKinds.size)]
                cells[i] = TileState(kind, random.nextInt(4))
            }
        }

        // Ensure at least one asymmetric/2-fold tile appears on the board so rotation matters.
        if (cells.none { it.kind.symmetryPeriod > 1 }) {
            val rotatableKind = pickedKinds.firstOrNull { it.symmetryPeriod > 1 }
                ?: tilePool.first { it.symmetryPeriod == 4 }
            val center = (size / 2) * size + (size / 2)
            cells[center] = TileState(rotatableKind, random.nextInt(4))
            if (size >= 3) {
                cells[0] = TileState(rotatableKind, random.nextInt(4))
            }
        }

        // Ensure at least two distinct tile kinds exist on the board.
        if (cells.map { it.kind }.toSet().size < 2) {
            val altKind = pickedKinds.firstOrNull { it != cells[0].kind }
                ?: tilePool.first { it != cells[0].kind }
            cells[0] = TileState(altKind, random.nextInt(4))
        }

        return Board(size, cells)
    }

    /**
     * Builds the exact solved 3x3 board for a connected zellige composition.
     * Symmetry periods match the on-device pixel-symmetry test:
     * - Center tile: FOUR_FOLD (period 1)
     * - Edge tiles: NONE (period 4, facing outward N/E/S/W)
     * - Corner tiles: TWO_FOLD for FEZ_SALTIRE (straight diagonal band), NONE for the other 5.
     */
    private fun buildCompositionTarget(compositionId: CompositionId): Board {
        val cornerPeriod = if (compositionId == CompositionId.FEZ_SALTIRE) {
            SymmetryPeriod.TWO_FOLD
        } else {
            SymmetryPeriod.NONE
        }

        val centerKind = TileKind(
            motif = TileMotif.EIGHT_STAR,
            palette = TilePalette.BLUE_GOLD,
            compositionPiece = CompositionPiece(
                compositionId = compositionId,
                groupId = "center",
                sourceRow = 1,
                sourceCol = 1,
                symmetryPeriod = SymmetryPeriod.FOUR_FOLD,
            ),
        )
        val edgeKind = TileKind(
            motif = TileMotif.DIRECTIONAL_CHEVRON,
            palette = TilePalette.EMERALD_IVORY,
            compositionPiece = CompositionPiece(
                compositionId = compositionId,
                groupId = "edge",
                sourceRow = 0,
                sourceCol = 1,
                symmetryPeriod = SymmetryPeriod.NONE,
            ),
        )
        val cornerKind = TileKind(
            motif = TileMotif.CORNER_PETAL,
            palette = TilePalette.OCHRE_BLUE,
            compositionPiece = CompositionPiece(
                compositionId = compositionId,
                groupId = "corner",
                sourceRow = 0,
                sourceCol = 0,
                symmetryPeriod = cornerPeriod,
            ),
        )

        val cells = if (compositionId == CompositionId.FEZ_SALTIRE) {
            listOf(
                TileState(cornerKind, 0), TileState(edgeKind, 0), TileState(cornerKind, 1),
                TileState(edgeKind, 3), TileState(centerKind, 0), TileState(edgeKind, 1),
                TileState(cornerKind, 1), TileState(edgeKind, 2), TileState(cornerKind, 0),
            )
        } else {
            listOf(
                TileState(cornerKind, 0), TileState(edgeKind, 0), TileState(cornerKind, 1),
                TileState(edgeKind, 3), TileState(centerKind, 0), TileState(edgeKind, 1),
                TileState(cornerKind, 3), TileState(edgeKind, 2), TileState(cornerKind, 2),
            )
        }
        return Board(size = 3, cells = cells)
    }

    private fun pickKindsForLevel(config: LevelConfig, random: Random): List<TileKind> {
        val asymmetric = tilePool.filter { it.symmetryPeriod == 4 }.shuffled(random)
        val twoFold = tilePool.filter { it.symmetryPeriod == 2 }.shuffled(random)
        val fourFold = tilePool.filter { it.symmetryPeriod == 1 }.shuffled(random)

        val targetCount = config.distinctKindsTarget.coerceIn(2, tilePool.size)
        val selected = mutableListOf<TileKind>()

        // Always include asymmetric motifs so players reliably encounter meaningful rotations.
        val minAsymmetric = if (config.number <= 5) 1 else 2
        selected.addAll(asymmetric.take(minAsymmetric.coerceAtMost(targetCount)))

        // Introduce 2-fold and 4-fold symmetric tiles starting early to teach symmetry rules.
        if (selected.size < targetCount && config.number >= 2) {
            selected.add(twoFold.first())
        }
        if (selected.size < targetCount && config.number >= 4) {
            selected.add(fourFold.first())
        }

        val remaining = (asymmetric + twoFold + fourFold).filter { it !in selected }.shuffled(random)
        for (kind in remaining) {
            if (selected.size >= targetCount) break
            selected.add(kind)
        }
        return selected
    }

    private fun scrambleBoard(target: Board, config: LevelConfig, random: Random): Board {
        var board = target
        val cellCount = board.cells.size

        // Apply valid swaps first (when enabled).
        if (config.swapsEnabled && config.swapScrambleCount > 0) {
            repeat(config.swapScrambleCount) {
                val a = random.nextInt(cellCount)
                // Try to swap two cells with different tile kinds so the swap is meaningful.
                val differentKindIndices = board.cells.indices.filter { b ->
                    b != a && board.cells[b].kind != board.cells[a].kind
                }
                val b = if (differentKindIndices.isNotEmpty()) {
                    differentKindIndices[random.nextInt(differentKindIndices.size)]
                } else {
                    (a + 1 + random.nextInt(cellCount - 1)) % cellCount
                }
                board = board.withSwappedTiles(a, b)
            }
        }

        // Apply valid clockwise rotations across distinct rotatable cells.
        val rotRange = (config.rotationScrambleMax - config.rotationScrambleMin + 1).coerceAtLeast(1)
        val rotateTargetsCount = (config.rotationScrambleMin + random.nextInt(rotRange))
            .coerceAtMost(cellCount)

        val rotatableIndices = board.cells.indices
            .filter { board.cells[it].kind.symmetryPeriod > 1 }
            .shuffled(random)
        val chosen = rotatableIndices.take(rotateTargetsCount)

        for (idx in chosen) {
            val period = board.cells[idx].kind.symmetryPeriod
            val turns = 1 + random.nextInt((period - 1).coerceAtLeast(1))
            repeat(turns) {
                board = board.withRotatedTile(idx)
            }
        }

        return board
    }

    private fun forceValidScramble(target: Board, config: LevelConfig, random: Random): Board {
        var board = target
        val indices = board.cells.indices.shuffled(random)

        if (config.swapsEnabled && config.swapScrambleCount > 0) {
            val first = indices.first()
            val other = indices.firstOrNull { board.cells[it].kind != board.cells[first].kind }
            if (other != null) {
                board = board.withSwappedTiles(first, other)
            }
        }

        var rotated = 0
        for (idx in indices) {
            if (board.cells[idx].kind.symmetryPeriod <= 1) continue
            board = board.withRotatedTile(idx)
            rotated++
            if (rotated >= config.minMismatchedTiles) break
        }

        // Extra rotations if needed to satisfy minOptimalMoves.
        if (board.isVisuallyEqualTo(target)) {
            val anyRotatable = indices.firstOrNull { board.cells[it].kind.symmetryPeriod > 1 }
                ?: error("Target board contains no rotatable tiles")
            board = board.withRotatedTile(anyRotatable)
        }
        return board
    }

    private fun isTargetInteresting(target: Board, config: LevelConfig): Boolean {
        val kindsPresent = target.cells.map { it.kind }.toSet().size
        val rotatableCount = target.cells.count { it.kind.symmetryPeriod > 1 }
        return kindsPresent >= 2 && rotatableCount >= config.minMismatchedTiles
    }

    private fun isScrambleAcceptable(target: Board, scrambled: Board, config: LevelConfig): Boolean {
        if (scrambled.isVisuallyEqualTo(target)) return false

        val mismatched = scrambled.mismatchedIndices(target).size
        if (mismatched < config.minMismatchedTiles) return false

        if (config.swapsEnabled && config.swapScrambleCount > 0) {
            val kindMismatches = target.cells.indices.count { i ->
                scrambled.cells[i].kind != target.cells[i].kind
            }
            if (kindMismatches < 2) return false
        }
        return true
    }

    private fun buildTilePool(): List<TileKind> = listOf(
        // Asymmetric (period 4)
        TileKind(TileMotif.CORNER_PETAL, TilePalette.BLUE_GOLD),
        TileKind(TileMotif.CORNER_PETAL, TilePalette.EMERALD_IVORY),
        TileKind(TileMotif.DIAGONAL_SPLIT, TilePalette.OCHRE_BLUE),
        TileKind(TileMotif.DIAGONAL_SPLIT, TilePalette.EMERALD_GOLD),
        TileKind(TileMotif.L_INTERLACE, TilePalette.BLUE_GOLD),
        TileKind(TileMotif.L_INTERLACE, TilePalette.OCHRE_BLUE),
        TileKind(TileMotif.DIRECTIONAL_CHEVRON, TilePalette.EMERALD_IVORY),
        TileKind(TileMotif.DIRECTIONAL_CHEVRON, TilePalette.BLUE_GOLD),
        // 2-fold symmetric (period 2)
        TileKind(TileMotif.TWIN_BAND, TilePalette.OCHRE_BLUE),
        TileKind(TileMotif.TWIN_BAND, TilePalette.EMERALD_GOLD),
        TileKind(TileMotif.HOURGLASS, TilePalette.BLUE_GOLD),
        TileKind(TileMotif.DUAL_DIAMOND, TilePalette.EMERALD_IVORY),
        // 4-fold symmetric (period 1)
        TileKind(TileMotif.EIGHT_STAR, TilePalette.BLUE_GOLD),
        TileKind(TileMotif.EIGHT_STAR, TilePalette.EMERALD_GOLD),
        TileKind(TileMotif.CROSS_ROSETTE, TilePalette.OCHRE_BLUE),
    )
}
