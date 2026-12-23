package com.zellige

import android.util.Log
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zellige.ui.canvas.Composition3x3
import com.zellige.ui.canvas.CompositionTileArtwork
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * On-device instrumented pixel test verifying every 3x3 zellige composition's
 * rendered tiles and declared rotational symmetry against the actual GPU renderer.
 */
@RunWith(AndroidJUnit4::class)
class CompositionSymmetryInstrumentedTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private data class RenderRequest(
        val composition: Composition3x3,
        val row: Int,
        val col: Int,
        val rotationDegrees: Float,
    )

    private data class CompareResult(
        val mismatchRatio: Double,
        val mismatchedPixels: Int,
        val totalPixels: Int,
        val maxChannelDiff: Int,
    )

    @Test
    fun allCompositionsMatchSymmetryAndIdenticalTileSpecsPixelForPixel() {
        val tilePx = 120
        var request by mutableStateOf(
            RenderRequest(Composition3x3.ALGIERS_STAR, row = 0, col = 0, rotationDegrees = 0f)
        )

        composeTestRule.setContent {
            val density = LocalDensity.current
            val tileDp = with(density) { tilePx.toDp() }
            CompositionTileArtwork(
                composition = request.composition,
                sourceRow = request.row,
                sourceCol = request.col,
                rotationDegrees = request.rotationDegrees,
                modifier = Modifier
                    .size(tileDp)
                    .testTag("tile_under_test"),
            )
        }

        fun render(comp: Composition3x3, row: Int, col: Int, rotDeg: Float): ImageBitmap {
            composeTestRule.runOnIdle {
                request = RenderRequest(comp, row, col, rotDeg)
            }
            composeTestRule.waitForIdle()
            return composeTestRule.onNodeWithTag("tile_under_test").captureToImage()
        }

        val failures = mutableListOf<String>()

        for (comp in Composition3x3.entries) {
            val specs = comp.tileSpecs
            val canonicalByGroup = specs.groupBy { it.groupId }
                .mapValues { (_, list) -> list.first { it.rotationFromCanonical == 0 } }

            // 1. Render all 9 solved tiles at 0° rotation
            val renderedTiles = mutableMapOf<Pair<Int, Int>, ImageBitmap>()
            for (spec in specs) {
                renderedTiles[spec.row to spec.col] = render(comp, spec.row, spec.col, 0f)
            }

            // 2. Check tiles marked in the same group match pixel-for-pixel after rotating the canonical tile
            for (spec in specs) {
                val canonical = canonicalByGroup.getValue(spec.groupId)
                if (spec.row == canonical.row && spec.col == canonical.col) continue

                val rotDeg = spec.rotationFromCanonical * 90f
                val rotatedCanonical = render(comp, canonical.row, canonical.col, rotDeg)
                val targetTile = renderedTiles.getValue(spec.row to spec.col)
                val cmp = compareBitmaps(rotatedCanonical, targetTile)

                val summary =
                    "${comp.name} group=${spec.groupId} canonical(${canonical.row},${canonical.col})@${rotDeg.toInt()}° " +
                        "vs (${spec.row},${spec.col}): mismatch=${"%.4f".format(cmp.mismatchRatio * 100)}% " +
                        "(${cmp.mismatchedPixels}/${cmp.totalPixels}), maxDiff=${cmp.maxChannelDiff}"
                Log.i(TAG, summary)

                if (cmp.mismatchRatio > MAX_ALLOWED_MISMATCH_RATIO) {
                    failures.add("GROUP MISMATCH: $summary")
                }
            }

            // 3. Check each canonical tile's declared self-symmetry period
            for ((groupId, canonical) in canonicalByGroup) {
                val base = renderedTiles.getValue(canonical.row to canonical.col)
                for (step in 1..3) {
                    val rotated = render(comp, canonical.row, canonical.col, step * 90f)
                    val cmp = compareBitmaps(base, rotated)
                    val shouldMatch = (step % canonical.symmetryPeriod) == 0

                    val summary =
                        "${comp.name} self $groupId(${canonical.row},${canonical.col}) " +
                            "period=${canonical.symmetryPeriod} rot=${step * 90}° expectedMatch=$shouldMatch: " +
                            "mismatch=${"%.4f".format(cmp.mismatchRatio * 100)}% " +
                            "(${cmp.mismatchedPixels}/${cmp.totalPixels}), maxDiff=${cmp.maxChannelDiff}"
                    Log.i(TAG, summary)

                    if (shouldMatch && cmp.mismatchRatio > MAX_ALLOWED_MISMATCH_RATIO) {
                        failures.add("SYMMETRY MISMATCH: $summary")
                    }
                    if (!shouldMatch && cmp.mismatchRatio < MIN_DIFFERENCE_RATIO) {
                        failures.add("OVER-SYMMETRIC (expected distinct): $summary")
                    }
                }
            }
        }

        assertTrue(
            "Found ${failures.size} symmetry/pixel failures:\n${failures.joinToString("\n")}",
            failures.isEmpty(),
        )
    }

    private fun compareBitmaps(a: ImageBitmap, b: ImageBitmap): CompareResult {
        val pa = a.toPixelMap()
        val pb = b.toPixelMap()
        val w = minOf(pa.width, pb.width)
        val h = minOf(pa.height, pb.height)
        val total = w * h
        var mismatched = 0
        var maxDiff = 0

        for (y in 0 until h) {
            for (x in 0 until w) {
                val ca = pa[x, y]
                val cb = pb[x, y]
                val dr = abs((ca.red - cb.red) * 255f).toInt()
                val dg = abs((ca.green - cb.green) * 255f).toInt()
                val db = abs((ca.blue - cb.blue) * 255f).toInt()
                val da = abs((ca.alpha - cb.alpha) * 255f).toInt()
                val diff = maxOf(dr, dg, db, da)
                if (diff > maxDiff) maxDiff = diff
                if (diff > CHANNEL_AA_TOLERANCE) {
                    mismatched++
                }
            }
        }

        return CompareResult(
            mismatchRatio = mismatched.toDouble() / total.toDouble(),
            mismatchedPixels = mismatched,
            totalPixels = total,
            maxChannelDiff = maxDiff,
        )
    }

    companion object {
        private const val TAG = "ZelligeSymmetryTest"
        private const val CHANNEL_AA_TOLERANCE = 14
        private const val MAX_ALLOWED_MISMATCH_RATIO = 0.005 // 0.5% AA tolerance
        private const val MIN_DIFFERENCE_RATIO = 0.01 // distinct rotations must visibly differ (>= 1%)
    }
}
