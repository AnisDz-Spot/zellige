package com.zellige.core.scoring

import kotlin.math.ceil

/**
 * Computes 1–3 stars for a solved level.
 *
 * - 3 stars: solved in <= [parMoves] with NO hint used
 * - 2 stars: solved in <= ceil(parMoves * 1.4), OR solved with a hint within that threshold
 * - 1 star: solved above the 2-star threshold
 *
 * A hinted level earns at most 2 stars.
 */
object StarRating {
    const val MAX_STARS = 3
    const val MAX_STARS_WITH_HINT = 2
    private const val TWO_STAR_MULTIPLIER = 1.4

    fun twoStarMaxMoves(parMoves: Int): Int {
        require(parMoves >= 1) { "parMoves must be >= 1" }
        return ceil(parMoves * TWO_STAR_MULTIPLIER).toInt()
    }

    fun calculate(moves: Int, parMoves: Int, usedHint: Boolean): Int {
        require(moves >= 0) { "moves must be >= 0" }
        require(parMoves >= 1) { "parMoves must be >= 1" }

        val rawStars = when {
            moves <= parMoves -> 3
            moves <= twoStarMaxMoves(parMoves) -> 2
            else -> 1
        }
        return if (usedHint) rawStars.coerceAtMost(MAX_STARS_WITH_HINT) else rawStars
    }
}
