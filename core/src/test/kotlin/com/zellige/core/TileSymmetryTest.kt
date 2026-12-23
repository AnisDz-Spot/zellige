package com.zellige.core

import com.zellige.core.model.Board
import com.zellige.core.model.TileKind
import com.zellige.core.model.TileMotif
import com.zellige.core.model.TilePalette
import com.zellige.core.model.TileState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TileSymmetryTest {

    private val fourFold = TileKind(TileMotif.EIGHT_STAR, TilePalette.BLUE_GOLD)
    private val twoFold = TileKind(TileMotif.TWIN_BAND, TilePalette.OCHRE_BLUE)
    private val asymmetric = TileKind(TileMotif.CORNER_PETAL, TilePalette.BLUE_GOLD)
    private val otherPalette = TileKind(TileMotif.CORNER_PETAL, TilePalette.EMERALD_IVORY)

    @Test
    fun fourFoldSymmetryMatchesAllRotations() {
        val base = TileState(fourFold, 0)
        for (rot in -4..7) {
            val candidate = TileState(fourFold, rot)
            assertTrue("Expected rotation $rot to match 4-fold tile", base.matchesVisually(candidate))
            assertEquals(0, base.clockwiseStepsToMatch(candidate))
        }
    }

    @Test
    fun twoFoldSymmetryMatchesOppositeRotations() {
        val rot0 = TileState(twoFold, 0)
        val rot1 = TileState(twoFold, 1)
        val rot2 = TileState(twoFold, 2)
        val rot3 = TileState(twoFold, 3)

        assertTrue(rot0.matchesVisually(rot2))
        assertTrue(rot1.matchesVisually(rot3))
        assertFalse(rot0.matchesVisually(rot1))
        assertFalse(rot2.matchesVisually(rot3))

        assertEquals(0, rot0.clockwiseStepsToMatch(rot2))
        assertEquals(1, rot0.clockwiseStepsToMatch(rot1))
        assertEquals(1, rot1.clockwiseStepsToMatch(rot2))
        assertEquals(1, rot3.clockwiseStepsToMatch(rot0))
    }

    @Test
    fun asymmetricTileRequiresExactRotation() {
        val rot0 = TileState(asymmetric, 0)
        val rot1 = TileState(asymmetric, 1)
        val rot2 = TileState(asymmetric, 2)
        val rot3 = TileState(asymmetric, 3)

        assertTrue(rot0.matchesVisually(TileState(asymmetric, 4)))
        assertTrue(rot3.matchesVisually(TileState(asymmetric, -1)))
        assertFalse(rot0.matchesVisually(rot1))
        assertFalse(rot0.matchesVisually(rot2))
        assertFalse(rot0.matchesVisually(rot3))

        assertEquals(1, rot0.clockwiseStepsToMatch(rot1))
        assertEquals(2, rot0.clockwiseStepsToMatch(rot2))
        assertEquals(3, rot0.clockwiseStepsToMatch(rot3))
        assertEquals(1, rot3.clockwiseStepsToMatch(rot0))
    }

    @Test
    fun differentKindsNeverMatchVisually() {
        val a = TileState(asymmetric, 0)
        val b = TileState(otherPalette, 0)

        assertFalse(a.matchesVisually(b))
        assertNull(a.clockwiseStepsToMatch(b))
    }

    @Test
    fun boardEqualityHandlesDuplicateAndSymmetricTiles() {
        val target = Board(
            size = 2,
            cells = listOf(
                TileState(twoFold, 0),
                TileState(twoFold, 0),
                TileState(fourFold, 0),
                TileState(asymmetric, 2),
            ),
        )
        // Swap the two identical twoFold tiles and rotate symmetric tiles by their period.
        val visuallyIdentical = Board(
            size = 2,
            cells = listOf(
                TileState(twoFold, 2),
                TileState(twoFold, 2),
                TileState(fourFold, 3),
                TileState(asymmetric, 2),
            ),
        )
        assertTrue(visuallyIdentical.isVisuallyEqualTo(target))
        assertTrue(visuallyIdentical.mismatchedIndices(target).isEmpty())
    }
}
