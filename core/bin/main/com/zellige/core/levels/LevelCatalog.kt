package com.zellige.core.levels

import com.zellige.core.generator.LevelGenerator
import com.zellige.core.model.LevelConfig
import com.zellige.core.model.Puzzle

/**
 * Defines the 50-level gradual difficulty curve:
 * - Levels  1–5 : 3×3, rotation only, gentle intro
 * - Levels  6–10: 3×3, rotation only, fuller scrambles with mixed symmetries
 * - Levels 11–20: 3×3, rotation + swaps introduced
 * - Levels 21–35: 4×4, rotation + swaps
 * - Levels 36–50: 5×5, rotation + swaps
 */
object LevelCatalog {
    const val TOTAL_LEVELS = 50
    const val FIRST_SWAP_LEVEL = 11
    private const val BASE_SEED = 0x5A31_116EL
    private const val SEED_STRIDE = 1_000_003L

    val allConfigs: List<LevelConfig> = (1..TOTAL_LEVELS).map(::configForLevel)

    fun configForLevel(levelNumber: Int): LevelConfig {
        require(levelNumber in 1..TOTAL_LEVELS) {
            "Level number must be in 1..$TOTAL_LEVELS, was $levelNumber"
        }

        val seed = BASE_SEED + levelNumber * SEED_STRIDE
        return when (levelNumber) {
            in 1..5 -> {
                val step = levelNumber - 1
                LevelConfig(
                    number = levelNumber,
                    size = 3,
                    swapsEnabled = false,
                    seed = seed,
                    distinctKindsTarget = if (levelNumber <= 2) 2 else 3,
                    rotationScrambleMin = 3 + step / 2,
                    rotationScrambleMax = 4 + step / 2,
                    swapScrambleCount = 0,
                    minMismatchedTiles = 3 + (step / 3),
                    minOptimalMoves = 3 + step / 2,
                )
            }
            in 6..10 -> {
                val step = levelNumber - 6
                LevelConfig(
                    number = levelNumber,
                    size = 3,
                    swapsEnabled = false,
                    seed = seed,
                    distinctKindsTarget = 3 + (step / 3),
                    rotationScrambleMin = 5 + step / 2,
                    rotationScrambleMax = 7 + (step / 3),
                    swapScrambleCount = 0,
                    minMismatchedTiles = 4 + (step / 2),
                    minOptimalMoves = 5 + step / 2,
                )
            }
            in 11..20 -> {
                val step = levelNumber - 11
                LevelConfig(
                    number = levelNumber,
                    size = 3,
                    swapsEnabled = true,
                    seed = seed,
                    distinctKindsTarget = 3 + (step / 4),
                    rotationScrambleMin = 4 + step / 3,
                    rotationScrambleMax = 5 + step / 3,
                    swapScrambleCount = when {
                        levelNumber <= 12 -> 1
                        levelNumber <= 16 -> 2
                        else -> 3
                    },
                    minMismatchedTiles = 4 + step / 4,
                    minOptimalMoves = 6 + step / 3,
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
