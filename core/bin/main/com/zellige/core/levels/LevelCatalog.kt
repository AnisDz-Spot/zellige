package com.zellige.core.levels

import com.zellige.core.generator.LevelGenerator
import com.zellige.core.model.CompositionId
import com.zellige.core.model.LevelConfig
import com.zellige.core.model.Puzzle

/**
 * Defines the 50-level gradual difficulty curve:
 * - Levels  1–10: 3×3 connected compositions, rotation only (Level 1 = 1 wrong, Level 2 = 2 wrong, gentle ramp)
 * - Levels 11–20: 3×3 connected compositions, tap to rotate + drag to swap
 * - Levels 21–35: 4×4 procedural tiles, tap to rotate + drag to swap
 * - Levels 36–50: 5×5 procedural tiles, tap to rotate + drag to swap
 */
object LevelCatalog {
    const val TOTAL_LEVELS = 50
    const val FIRST_SWAP_LEVEL = 11
    private const val BASE_SEED = 0x5A31_116EL
    private const val SEED_STRIDE = 1_000_003L

    private val compositions3x3 = CompositionId.entries

    val allConfigs: List<LevelConfig> = (1..TOTAL_LEVELS).map(::configForLevel)

    fun configForLevel(levelNumber: Int): LevelConfig {
        require(levelNumber in 1..TOTAL_LEVELS) {
            "Level number must be in 1..$TOTAL_LEVELS, was $levelNumber"
        }

        val seed = BASE_SEED + levelNumber * SEED_STRIDE
        return when (levelNumber) {
            1 -> LevelConfig(
                number = 1,
                size = 3,
                swapsEnabled = false,
                seed = seed,
                distinctKindsTarget = 3,
                rotationScrambleMin = 1,
                rotationScrambleMax = 1,
                swapScrambleCount = 0,
                minMismatchedTiles = 1,
                minOptimalMoves = 1,
                compositionId = CompositionId.ALGIERS_STAR,
            )
            2 -> LevelConfig(
                number = 2,
                size = 3,
                swapsEnabled = false,
                seed = seed,
                distinctKindsTarget = 3,
                rotationScrambleMin = 2,
                rotationScrambleMax = 2,
                swapScrambleCount = 0,
                minMismatchedTiles = 2,
                minOptimalMoves = 2,
                compositionId = CompositionId.CASBAH_FRAME,
            )
            in 3..10 -> {
                val comp = compositions3x3[(levelNumber - 1) % compositions3x3.size]
                val wrongCount = when (levelNumber) {
                    3 -> 3
                    4 -> 3
                    5 -> 4
                    6 -> 4
                    7 -> 5
                    8 -> 5
                    9 -> 6
                    else -> 7
                }
                LevelConfig(
                    number = levelNumber,
                    size = 3,
                    swapsEnabled = false,
                    seed = seed,
                    distinctKindsTarget = 3,
                    rotationScrambleMin = wrongCount,
                    rotationScrambleMax = (wrongCount + 1).coerceAtMost(8),
                    swapScrambleCount = 0,
                    minMismatchedTiles = wrongCount,
                    minOptimalMoves = wrongCount,
                    compositionId = comp,
                )
            }
            in 11..20 -> {
                val step = levelNumber - 11
                val comp = compositions3x3[step % compositions3x3.size]
                LevelConfig(
                    number = levelNumber,
                    size = 3,
                    swapsEnabled = true,
                    seed = seed,
                    distinctKindsTarget = 3,
                    rotationScrambleMin = (2 + step / 3).coerceAtMost(6),
                    rotationScrambleMax = (3 + step / 3).coerceAtMost(7),
                    swapScrambleCount = when {
                        levelNumber <= 12 -> 1
                        levelNumber <= 16 -> 2
                        else -> 3
                    },
                    minMismatchedTiles = (3 + step / 3).coerceAtMost(7),
                    minOptimalMoves = 4 + step / 2,
                    compositionId = comp,
                )
            }
            in 21..35 -> {
                val step = levelNumber - 21
                LevelConfig(
                    number = levelNumber,
                    size = 4,
                    swapsEnabled = true,
                    seed = seed,
                    distinctKindsTarget = 4 + step / 6,
                    rotationScrambleMin = 6 + step / 3,
                    rotationScrambleMax = 8 + step / 3,
                    swapScrambleCount = 2 + step / 5,
                    minMismatchedTiles = 6 + step / 4,
                    minOptimalMoves = 9 + step / 3,
                )
            }
            else -> { // 36..50
                val step = levelNumber - 36
                LevelConfig(
                    number = levelNumber,
                    size = 5,
                    swapsEnabled = true,
                    seed = seed,
                    distinctKindsTarget = 5 + step / 5,
                    rotationScrambleMin = 9 + step / 3,
                    rotationScrambleMax = 12 + step / 3,
                    swapScrambleCount = 3 + step / 4,
                    minMismatchedTiles = 9 + step / 4,
                    minOptimalMoves = 13 + step / 3,
                )
            }
        }
    }

    fun generateLevel(levelNumber: Int): Puzzle =
        LevelGenerator.generate(configForLevel(levelNumber))
}
