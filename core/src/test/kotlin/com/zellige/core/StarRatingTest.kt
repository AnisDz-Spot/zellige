package com.zellige.core

import com.zellige.core.scoring.StarRating
import org.junit.Assert.assertEquals
import org.junit.Test

class StarRatingTest {

    @Test
    fun awardsThreeStarsAtOrBelowParWithoutHint() {
        assertEquals(3, StarRating.calculate(moves = 10, parMoves = 10, usedHint = false))
        assertEquals(3, StarRating.calculate(moves = 8, parMoves = 10, usedHint = false))
    }

    @Test
    fun awardsTwoStarsUpToThreshold() {
        // ceil(10 * 1.4) = 14
        assertEquals(14, StarRating.twoStarMaxMoves(10))
        assertEquals(2, StarRating.calculate(moves = 11, parMoves = 10, usedHint = false))
        assertEquals(2, StarRating.calculate(moves = 14, parMoves = 10, usedHint = false))
    }

    @Test
    fun awardsOneStarAboveThreshold() {
        assertEquals(1, StarRating.calculate(moves = 15, parMoves = 10, usedHint = false))
        assertEquals(1, StarRating.calculate(moves = 40, parMoves = 10, usedHint = false))
    }

    @Test
    fun hintCapsStarsAtTwoEvenAtOrBelowPar() {
        assertEquals(2, StarRating.calculate(moves = 5, parMoves = 10, usedHint = true))
        assertEquals(2, StarRating.calculate(moves = 10, parMoves = 10, usedHint = true))
        assertEquals(2, StarRating.calculate(moves = 14, parMoves = 10, usedHint = true))
        assertEquals(1, StarRating.calculate(moves = 15, parMoves = 10, usedHint = true))
    }
}
