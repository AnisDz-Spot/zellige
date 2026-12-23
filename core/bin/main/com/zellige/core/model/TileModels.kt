package com.zellige.core.model

/**
 * Rotational symmetry order expressed as the smallest positive number of
 * clockwise 90-degree turns after which a tile looks identical again.
 */
enum class SymmetryPeriod(val period: Int) {
    /** 4-fold rotational symmetry: 0°, 90°, 180°, 270° all look identical. */
    FOUR_FOLD(1),

    /** 2-fold rotational symmetry: 0° ≡ 180° and 90° ≡ 270°. */
    TWO_FOLD(2),

    /** Asymmetric: all four 90-degree orientations are visually distinct. */
    NONE(4),
}

/**
 * Procedural Maghrebi / Zellige geometric tile motifs.
 * Each motif carries its exact rotational symmetry period.
 */
enum class TileMotif(val symmetryPeriod: SymmetryPeriod) {
    CORNER_PETAL(SymmetryPeriod.NONE),
    DIAGONAL_SPLIT(SymmetryPeriod.NONE),
    L_INTERLACE(SymmetryPeriod.NONE),
    DIRECTIONAL_CHEVRON(SymmetryPeriod.NONE),
    TWIN_BAND(SymmetryPeriod.TWO_FOLD),
    HOURGLASS(SymmetryPeriod.TWO_FOLD),
    DUAL_DIAMOND(SymmetryPeriod.TWO_FOLD),
    EIGHT_STAR(SymmetryPeriod.FOUR_FOLD),
    CROSS_ROSETTE(SymmetryPeriod.FOUR_FOLD),
}

/**
 * Warm Zellige color pairings (deep blue, emerald, ochre, ivory).
 */
enum class TilePalette {
    BLUE_GOLD,
    EMERALD_IVORY,
    OCHRE_BLUE,
    EMERALD_GOLD,
}

/**
 * Connected 3x3 Maghrebi / Algerian zellige compositions rendered from unified
 * full-board vector coordinates in the UI layer.
 */
enum class CompositionId {
    ALGIERS_STAR,
    CASBAH_FRAME,
    TLEMCEN_ROSETTE,
    SAHARA_DIAMOND,
    FOUNTAIN_COURTYARD,
    FEZ_SALTIRE,
}

/**
 * Metadata linking a tile back to its canonical slice inside a [CompositionId].
 */
data class CompositionPiece(
    val compositionId: CompositionId,
    val groupId: String,
    val sourceRow: Int,
    val sourceCol: Int,
    val symmetryPeriod: SymmetryPeriod,
)

/**
 * Visual tile identity independent of rotation.
 * For connected composition levels, [compositionPiece] identifies the cut slice;
 * for 4x4/5x5 levels (until their composition art is added), [compositionPiece] is null
 * and [motif]/[palette] render the standalone procedural tile.
 */
data class TileKind(
    val motif: TileMotif,
    val palette: TilePalette,
    val compositionPiece: CompositionPiece? = null,
) {
    val symmetryPeriod: Int
        get() = compositionPiece?.symmetryPeriod?.period ?: motif.symmetryPeriod.period
}

/**
 * A tile instance on a board.
 * [rotation] represents clockwise 90-degree steps normalized to 0..3.
 */
data class TileState(
    val kind: TileKind,
    val rotation: Int,
) {
    val normalizedRotation: Int = normalizeRotation(rotation)

    fun rotatedClockwise(): TileState = copy(rotation = normalizeRotation(normalizedRotation + 1))

    fun withRotation(newRotation: Int): TileState = copy(rotation = normalizeRotation(newRotation))

    /**
     * Returns true when this tile looks visually identical to [other],
     * respecting the motif's rotational symmetry.
     */
    fun matchesVisually(other: TileState): Boolean {
        if (kind != other.kind) return false
        val period = kind.symmetryPeriod
        return (normalizedRotation % period) == (other.normalizedRotation % period)
    }

    /**
     * Minimum number of clockwise 90-degree taps needed to make this tile
     * visually match [target], or null if they have different [TileKind]s.
     */
    fun clockwiseStepsToMatch(target: TileState): Int? {
        if (kind != target.kind) return null
        val period = kind.symmetryPeriod
        val from = normalizedRotation % period
        val to = target.normalizedRotation % period
        return (to - from + period) % period
    }

    companion object {
        fun normalizeRotation(rotation: Int): Int {
            val mod = rotation % 4
            return if (mod < 0) mod + 4 else mod
        }
    }
}

/**
 * Square grid of Zellige tiles stored in row-major order.
 */
data class Board(
    val size: Int,
    val cells: List<TileState>,
) {
    init {
        require(size >= 2) { "Board size must be at least 2, was $size" }
        require(cells.size == size * size) {
            "Expected ${size * size} cells for ${size}x$size board, got ${cells.size}"
        }
    }

    operator fun get(row: Int, col: Int): TileState {
        require(row in 0 until size && col in 0 until size) {
            "Out of bounds: ($row, $col) for size $size"
        }
        return cells[row * size + col]
    }

    fun indexOf(row: Int, col: Int): Int = row * size + col

    fun isVisuallyEqualTo(other: Board): Boolean {
        if (size != other.size) return false
        for (i in cells.indices) {
            if (!cells[i].matchesVisually(other.cells[i])) return false
        }
        return true
    }

    fun mismatchedIndices(target: Board): List<Int> {
        require(size == target.size) { "Board sizes must match" }
        return cells.indices.filter { !cells[it].matchesVisually(target.cells[it]) }
    }

    fun withRotatedTile(index: Int): Board {
        require(index in cells.indices) { "Tile index out of bounds: $index" }
        val updated = cells.toMutableList()
        updated[index] = updated[index].rotatedClockwise()
        return copy(cells = updated)
    }

    fun withSwappedTiles(indexA: Int, indexB: Int): Board {
        require(indexA in cells.indices && indexB in cells.indices) {
            "Tile indices out of bounds: $indexA, $indexB"
        }
        if (indexA == indexB) return this
        val updated = cells.toMutableList()
        val temp = updated[indexA]
        updated[indexA] = updated[indexB]
        updated[indexB] = temp
        return copy(cells = updated)
    }
}
