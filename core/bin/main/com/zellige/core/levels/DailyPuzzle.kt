package com.zellige.core.levels

import com.zellige.core.generator.LevelGenerator
import com.zellige.core.model.LevelConfig
import com.zellige.core.model.Puzzle
import java.time.LocalDate

/**
 * Deterministic daily puzzle seeded from a calendar date (YYYYMMDD).
 */
object DailyPuzzle {
    private const val DAILY_SALT = 0x2D9F_8A43L

    fun dateKey(date: LocalDate): String =
        "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)

    fun seedForDate(date: LocalDate): Long {
        val compactDate = date.year.toLong() * 10_000L + date.monthValue * 100L + date.dayOfMonth
        // SplitMix64-style finalizer so adjacent dates generate completely distinct puzzles.
        var z = compactDate xor DAILY_SALT
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    fun configForDate(date: LocalDate): LevelConfig = LevelConfig(
        number = 0,
        size = 4,
        swapsEnabled = true,
        seed = seedForDate(date),
        distinctKindsTarget = 5,
        rotationScrambleMin = 8,
        rotationScrambleMax = 11,
        swapScrambleCount = 4,
        minMismatchedTiles = 7,
        minOptimalMoves = 11,
        isDaily = true,
        dailyDateKey = dateKey(date),
    )

    fun generate(date: LocalDate): Puzzle =
        LevelGenerator.generate(configForDate(date))
}
