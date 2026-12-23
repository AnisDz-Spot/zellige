package com.zellige.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zellige.core.model.CompositionId
import com.zellige.ui.theme.ZelligeColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Symmetry metadata for one cell (row, col) inside a 3x3 continuous composition.
 */
data class TileSymmetrySpec(
    val row: Int,
    val col: Int,
    val groupId: String,
    /** Rotational symmetry period in 90-degree clockwise steps (1 = 4-fold, 2 = 2-fold, 4 = asymmetric). */
    val symmetryPeriod: Int,
    /** Clockwise 90-degree turns needed to map the canonical tile of [groupId] onto this cell. */
    val rotationFromCanonical: Int,
)

private fun radial4FoldSpecs(): List<TileSymmetrySpec> = listOf(
    TileSymmetrySpec(row = 0, col = 0, groupId = "corner", symmetryPeriod = 4, rotationFromCanonical = 0),
    TileSymmetrySpec(row = 0, col = 1, groupId = "edge", symmetryPeriod = 4, rotationFromCanonical = 0),
    TileSymmetrySpec(row = 0, col = 2, groupId = "corner", symmetryPeriod = 4, rotationFromCanonical = 1),
    TileSymmetrySpec(row = 1, col = 0, groupId = "edge", symmetryPeriod = 4, rotationFromCanonical = 3),
    TileSymmetrySpec(row = 1, col = 1, groupId = "center", symmetryPeriod = 1, rotationFromCanonical = 0),
    TileSymmetrySpec(row = 1, col = 2, groupId = "edge", symmetryPeriod = 4, rotationFromCanonical = 1),
    TileSymmetrySpec(row = 2, col = 0, groupId = "corner", symmetryPeriod = 4, rotationFromCanonical = 3),
    TileSymmetrySpec(row = 2, col = 1, groupId = "edge", symmetryPeriod = 4, rotationFromCanonical = 2),
    TileSymmetrySpec(row = 2, col = 2, groupId = "corner", symmetryPeriod = 4, rotationFromCanonical = 2),
)

private fun fezSaltireSpecs(): List<TileSymmetrySpec> = listOf(
    // Diagonal corner bands look identical under 180° rotation (2-fold symmetric).
    TileSymmetrySpec(row = 0, col = 0, groupId = "corner", symmetryPeriod = 2, rotationFromCanonical = 0),
    TileSymmetrySpec(row = 0, col = 1, groupId = "edge", symmetryPeriod = 4, rotationFromCanonical = 0),
    TileSymmetrySpec(row = 0, col = 2, groupId = "corner", symmetryPeriod = 2, rotationFromCanonical = 1),
    TileSymmetrySpec(row = 1, col = 0, groupId = "edge", symmetryPeriod = 4, rotationFromCanonical = 3),
    TileSymmetrySpec(row = 1, col = 1, groupId = "center", symmetryPeriod = 1, rotationFromCanonical = 0),
    TileSymmetrySpec(row = 1, col = 2, groupId = "edge", symmetryPeriod = 4, rotationFromCanonical = 1),
    TileSymmetrySpec(row = 2, col = 0, groupId = "corner", symmetryPeriod = 2, rotationFromCanonical = 1),
    TileSymmetrySpec(row = 2, col = 1, groupId = "edge", symmetryPeriod = 4, rotationFromCanonical = 2),
    TileSymmetrySpec(row = 2, col = 2, groupId = "corner", symmetryPeriod = 2, rotationFromCanonical = 0),
)

/**
 * Six visually distinct continuous 3x3 Maghrebi / Algerian zellige compositions.
 * Each artwork is drawn in unified full-board coordinates [0..side] x [0..side]
 * and sliced into 3x3 tiles so lines and colors align seamlessly across edges.
 */
enum class Composition3x3(
    val title: String,
    val symmetryLabel: String,
    val pieceCountLabel: String,
    val groutColor: Color,
    val tileSpecs: List<TileSymmetrySpec>,
) {
    ALGIERS_STAR(
        title = "Algiers Eight-Point Star",
        symmetryLabel = "4-fold radial",
        pieceCountLabel = "3 distinct pieces",
        groutColor = Color(0xFF0A1D38),
        tileSpecs = radial4FoldSpecs(),
    ),
    CASBAH_FRAME(
        title = "Casbah Interlaced Frame",
        symmetryLabel = "4-fold radial frame",
        pieceCountLabel = "3 distinct pieces",
        groutColor = Color(0xFFCBB68E),
        tileSpecs = radial4FoldSpecs(),
    ),
    TLEMCEN_ROSETTE(
        title = "Tlemcen Rosette",
        symmetryLabel = "4-fold floral (16 petals)",
        pieceCountLabel = "3 distinct pieces",
        groutColor = Color(0xFF063D2F),
        tileSpecs = radial4FoldSpecs(),
    ),
    SAHARA_DIAMOND(
        title = "Sahara Stepped Diamond",
        symmetryLabel = "4-fold calm diamond",
        pieceCountLabel = "3 distinct pieces",
        groutColor = Color(0xFFCFC0A2),
        tileSpecs = radial4FoldSpecs(),
    ),
    FOUNTAIN_COURTYARD(
        title = "Fountain Courtyard",
        symmetryLabel = "4-fold cross-axis",
        pieceCountLabel = "3 distinct pieces",
        groutColor = Color(0xFFD0BC95),
        tileSpecs = radial4FoldSpecs(),
    ),
    FEZ_SALTIRE(
        title = "Fez Broad Saltire",
        symmetryLabel = "4-fold cross (2-fold corners)",
        pieceCountLabel = "3 distinct pieces",
        groutColor = Color(0xFF834C10),
        tileSpecs = fezSaltireSpecs(),
    ),
}

fun CompositionId.toUiComposition(): Composition3x3 = when (this) {
    CompositionId.ALGIERS_STAR -> Composition3x3.ALGIERS_STAR
    CompositionId.CASBAH_FRAME -> Composition3x3.CASBAH_FRAME
    CompositionId.TLEMCEN_ROSETTE -> Composition3x3.TLEMCEN_ROSETTE
    CompositionId.SAHARA_DIAMOND -> Composition3x3.SAHARA_DIAMOND
    CompositionId.FOUNTAIN_COURTYARD -> Composition3x3.FOUNTAIN_COURTYARD
    CompositionId.FEZ_SALTIRE -> Composition3x3.FEZ_SALTIRE
}

/**
 * Renders a solved 3x3 [composition] either as one seamless artwork ([seamless] = true)
 * or sliced into 9 individual tiles separated by crisp ceramic gaps ([seamless] = false).
 */
@Composable
fun ZelligeCompositionBoard(
    composition: Composition3x3,
    seamless: Boolean,
    boardSizeDp: Dp,
    modifier: Modifier = Modifier,
) {
    val gap = if (seamless) 0.dp else 5.dp
    val outerPad = if (seamless) 0.dp else 5.dp
    val tileCorner = if (seamless) 0.dp else 6.dp

    if (seamless) {
        Box(
            modifier = modifier
                .size(boardSizeDp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.5.dp, ZelligeColors.WarmBorder, RoundedCornerShape(10.dp)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val s = min(size.width, size.height)
                drawZelligeComposition(composition, s)
            }
        }
    } else {
        Box(
            modifier = modifier
                .size(boardSizeDp)
                .clip(RoundedCornerShape(10.dp))
                .background(composition.groutColor)
                .border(1.5.dp, ZelligeColors.WarmBorder, RoundedCornerShape(10.dp))
                .padding(outerPad),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                for (row in 0 until 3) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        for (col in 0 until 3) {
                            CompositionTileSlice(
                                composition = composition,
                                sourceRow = row,
                                sourceCol = col,
                                cornerRadiusDp = tileCorner,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders the pure clipped tile artwork at [rotationDegrees] clockwise around its center,
 * with no screen-space bevel or rounded clipping. Used directly by symmetry pixel tests
 * and as the rotating layer inside glazed tiles.
 */
@Composable
fun CompositionTileArtwork(
    composition: Composition3x3,
    sourceRow: Int,
    sourceCol: Int,
    rotationDegrees: Float = 0f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val tileSide = min(size.width, size.height)
        val fullSide = tileSide * 3f
        withTransform({
            clipRect(left = 0f, top = 0f, right = tileSide, bottom = tileSide)
            rotate(degrees = rotationDegrees, pivot = Offset(tileSide / 2f, tileSide / 2f))
            translate(left = -sourceCol * tileSide, top = -sourceRow * tileSide)
        }) {
            drawZelligeComposition(composition, fullSide)
        }
    }
}

@Composable
private fun CompositionTileSlice(
    composition: Composition3x3,
    sourceRow: Int,
    sourceCol: Int,
    cornerRadiusDp: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val tileSide = min(size.width, size.height)
        val fullSide = tileSide * 3f
        val cornerPx = cornerRadiusDp.toPx()

        val clipPath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = tileSide,
                    bottom = tileSide,
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                )
            )
        }

        withTransform({
            clipPath(clipPath)
            translate(left = -sourceCol * tileSide, top = -sourceRow * tileSide)
        }) {
            drawZelligeComposition(composition, fullSide)
        }

        // Uniform symmetric ceramic rim so every edge reads cleanly under rotation
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.22f),
            size = Size(tileSide, tileSide),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = 1.6f),
        )
    }
}

/**
 * Unified full-board renderer. Coordinate space is [0..s] x [0..s] where each tile
 * occupies a square of width s/3. Every line intentionally crosses tile boundaries
 * (s/3 and 2s/3) cleanly so rotation/swapping visibly breaks the artwork.
 */
fun DrawScope.drawZelligeComposition(composition: Composition3x3, s: Float) {
    when (composition) {
        Composition3x3.ALGIERS_STAR -> drawAlgiersStar(s)
        Composition3x3.CASBAH_FRAME -> drawCasbahFrame(s)
        Composition3x3.TLEMCEN_ROSETTE -> drawTlemcenRosette(s)
        Composition3x3.SAHARA_DIAMOND -> drawSaharaDiamond(s)
        Composition3x3.FOUNTAIN_COURTYARD -> drawFountainCourtyard(s)
        Composition3x3.FEZ_SALTIRE -> drawFezSaltire(s)
    }
}

// ============================================================================
// 1. ALGIERS EIGHT-POINT STAR — Dominant radial Rub el Hizb on deep blue
//    (Clean corners — no pale diagonal bands/triangles; full edge diamonds.)
// ============================================================================
private fun DrawScope.drawAlgiersStar(s: Float) {
    val bg = Color(0xFF0F2F5E)
    val gold = Color(0xFFDF9E2B)
    val goldBright = Color(0xFFF0BE59)
    val ivory = Color(0xFFFAF3E3)
    val emerald = Color(0xFF0D6B53)
    val deep = Color(0xFF091D3B)
    val c = Offset(s / 2f, s / 2f)

    drawRect(color = bg, size = Size(s, s))

    // Four orthogonal gold rays with fully visible ivory diamonds inside generous margin
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(angle, pivot = c) {
            val ray = Path().apply {
                moveTo(s * 0.425f, s * 0.05f)
                lineTo(s * 0.575f, s * 0.05f)
                lineTo(s * 0.535f, s * 0.27f)
                lineTo(s * 0.465f, s * 0.27f)
                close()
            }
            drawPath(ray, color = gold)
            drawPath(ray, color = deep, style = Stroke(width = s * 0.011f, join = StrokeJoin.Miter))

            // Full ivory diamond clearly separated from the outer border
            drawPolygonDiamond(Offset(s * 0.50f, s * 0.125f), s * 0.044f, s * 0.056f, ivory)
            drawPolygonDiamondStroke(Offset(s * 0.50f, s * 0.125f), s * 0.044f, s * 0.056f, deep, s * 0.008f)
        }
    }

    // Four crisp golden corner rosettes anchored cleanly on pure deep blue
    val cornerInset = s * 0.145f
    val corners = listOf(
        Offset(cornerInset, cornerInset),
        Offset(s - cornerInset, cornerInset),
        Offset(s - cornerInset, s - cornerInset),
        Offset(cornerInset, s - cornerInset),
    )
    for (pt in corners) {
        drawCircle(color = gold, radius = s * 0.068f, center = pt)
        drawCircle(color = deep, radius = s * 0.068f, center = pt, style = Stroke(width = s * 0.012f))
        drawPolygonDiamond(pt, s * 0.036f, s * 0.036f, ivory)
    }

    // Huge outer 8-point star (Rub el Hizb — two overlapping squares crossing all tile seams)
    val outerSq = s * 0.54f
    val outerTL = Offset((s - outerSq) / 2f, (s - outerSq) / 2f)
    val strokeW = s * 0.048f

    drawRect(color = deep, topLeft = outerTL, size = Size(outerSq, outerSq), style = Stroke(strokeW * 1.32f, join = StrokeJoin.Miter))
    rotate(45f, pivot = c) {
        drawRect(color = deep, topLeft = outerTL, size = Size(outerSq, outerSq), style = Stroke(strokeW * 1.32f, join = StrokeJoin.Miter))
    }

    drawRect(color = emerald, topLeft = outerTL, size = Size(outerSq, outerSq))
    rotate(45f, pivot = c) {
        drawRect(color = emerald, topLeft = outerTL, size = Size(outerSq, outerSq))
    }

    drawRect(color = gold, topLeft = outerTL, size = Size(outerSq, outerSq), style = Stroke(strokeW, join = StrokeJoin.Miter))
    drawRect(color = ivory, topLeft = outerTL, size = Size(outerSq, outerSq), style = Stroke(strokeW * 0.24f, join = StrokeJoin.Miter))
    rotate(45f, pivot = c) {
        drawRect(color = goldBright, topLeft = outerTL, size = Size(outerSq, outerSq), style = Stroke(strokeW, join = StrokeJoin.Miter))
        drawRect(color = ivory, topLeft = outerTL, size = Size(outerSq, outerSq), style = Stroke(strokeW * 0.24f, join = StrokeJoin.Miter))
    }

    // Inner ivory 8-point blossom star inside the emerald core
    val innerStar = buildStarPath(c, outerR = s * 0.19f, innerR = s * 0.105f, points = 8)
    drawPath(innerStar, color = ivory)
    drawPath(innerStar, color = deep, style = Stroke(width = s * 0.01f, join = StrokeJoin.Miter))

    // Center jewel medallion
    drawCircle(color = bg, radius = s * 0.072f, center = c)
    drawCircle(color = gold, radius = s * 0.072f, center = c, style = Stroke(width = s * 0.014f))
    drawPolygonDiamond(c, s * 0.038f, s * 0.038f, ivory)
}

// ============================================================================
// 2. CASBAH INTERLACED FRAME — Heavy knotted outer square border on ivory
//    (Green curves plug cleanly into the inner edges of all 4 corner squares.)
// ============================================================================
private fun DrawScope.drawCasbahFrame(s: Float) {
    val ivory = Color(0xFFFAF3E3)
    val blue = Color(0xFF12386A)
    val emerald = Color(0xFF0E6B53)
    val ochre = Color(0xFFCC8222)
    val deep = Color(0xFF0A2040)
    val c = Offset(s / 2f, s / 2f)

    drawRect(color = ivory, size = Size(s, s))

    // Outer thin golden hairline framing the whole square
    drawRect(
        color = ochre,
        topLeft = Offset(s * 0.03f, s * 0.03f),
        size = Size(s * 0.94f, s * 0.94f),
        style = Stroke(width = s * 0.014f),
    )

    // Bold woven rectangular frame hugging the perimeter
    val fInset = s * 0.135f
    val fSize = s - fInset * 2f
    val ribbonW = s * 0.078f
    val knotS = s * 0.17f

    drawRect(
        color = blue,
        topLeft = Offset(fInset, fInset),
        size = Size(fSize, fSize),
        style = Stroke(width = ribbonW, join = StrokeJoin.Miter),
    )
    drawRect(
        color = ivory,
        topLeft = Offset(fInset, fInset),
        size = Size(fSize, fSize),
        style = Stroke(width = ribbonW * 0.22f, join = StrokeJoin.Miter),
    )

    // Four inward-pointing emerald arches drawn in layered passes BEFORE corner squares
    // so overlapping corner endpoints have zero draw-order asymmetry!
    val innerAnchor = fInset + knotS * 0.36f
    fun DrawScope.archPath() = Path().apply {
        moveTo(innerAnchor, innerAnchor)
        quadraticTo(s * 0.34f, s * 0.32f, s * 0.46f, s * 0.305f)
        lineTo(s * 0.54f, s * 0.305f)
        quadraticTo(s * 0.66f, s * 0.32f, s - innerAnchor, innerAnchor)
    }

    // Pass 1: blue struts & ochre edge knots
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(angle, pivot = c) {
            val archCenter = Offset(s * 0.50f, fInset)
            drawPolygonDiamond(archCenter, s * 0.095f, s * 0.068f, ochre)
            drawPolygonDiamond(archCenter, s * 0.05f, s * 0.036f, ivory)

            drawRect(
                color = blue,
                topLeft = Offset(s * 0.455f, fInset + s * 0.035f),
                size = Size(s * 0.09f, s * 0.22f),
            )
            drawRect(
                color = ivory,
                topLeft = Offset(s * 0.488f, fInset + s * 0.035f),
                size = Size(s * 0.024f, s * 0.22f),
            )
        }
    }

    // Pass 2: all 4 emerald outer arch strokes
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(angle, pivot = c) {
            drawPath(
                path = archPath(),
                color = emerald,
                style = Stroke(width = s * 0.038f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }

    // Pass 3: all 4 ivory inner arch lines (never occluded by another angle's emerald stroke!)
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(angle, pivot = c) {
            drawPath(
                path = archPath(),
                color = ivory,
                style = Stroke(width = s * 0.011f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }

    // Knotted square loops drawn ON TOP so the emerald curves meet them cleanly
    val knotOffsets = listOf(
        Offset(fInset - knotS / 2f, fInset - knotS / 2f),
        Offset(s - fInset - knotS / 2f, fInset - knotS / 2f),
        Offset(s - fInset - knotS / 2f, s - fInset - knotS / 2f),
        Offset(fInset - knotS / 2f, s - fInset - knotS / 2f),
    )
    for (tl in knotOffsets) {
        val kc = Offset(tl.x + knotS / 2f, tl.y + knotS / 2f)
        drawRect(color = ochre, topLeft = tl, size = Size(knotS, knotS))
        drawRect(color = deep, topLeft = tl, size = Size(knotS, knotS), style = Stroke(width = s * 0.013f))
        drawRect(
            color = ivory,
            topLeft = Offset(kc.x - knotS * 0.28f, kc.y - knotS * 0.28f),
            size = Size(knotS * 0.56f, knotS * 0.56f),
            style = Stroke(width = s * 0.018f),
        )
        drawPolygonDiamond(kc, knotS * 0.18f, knotS * 0.18f, blue)
    }

    // Central calm emerald rotated octagon/square-in-diamond motif
    val innerD = s * 0.225f
    drawPolygonDiamond(c, innerD, innerD, emerald)
    drawPolygonDiamondStroke(c, innerD, innerD, blue, s * 0.022f)
    drawRect(
        color = emerald,
        topLeft = Offset(c.x - s * 0.145f, c.y - s * 0.145f),
        size = Size(s * 0.29f, s * 0.29f),
    )
    drawRect(
        color = ochre,
        topLeft = Offset(c.x - s * 0.145f, c.y - s * 0.145f),
        size = Size(s * 0.29f, s * 0.29f),
        style = Stroke(width = s * 0.022f),
    )
    drawPolygonDiamond(c, s * 0.085f, s * 0.085f, ivory)
    drawCircle(color = blue, radius = s * 0.035f, center = c)
}

// ============================================================================
// 3. TLEMCEN ROSETTE — Truly 4-fold curved 16-petal flower inside golden halo
//    (16 petals = 4 petals per 90°, so alternating gold/blue repeats exactly.)
// ============================================================================
private fun DrawScope.drawTlemcenRosette(s: Float) {
    val emerald = Color(0xFF0A614A)
    val emeraldDark = Color(0xFF064232)
    val ivory = Color(0xFFFAF3E3)
    val gold = Color(0xFFE0A230)
    val blue = Color(0xFF123564)
    val c = Offset(s / 2f, s / 2f)

    drawRect(color = emerald, size = Size(s, s))

    // Four curved deep-blue corner leaves framing the circular rosette
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(angle, pivot = c) {
            val leaf = Path().apply {
                moveTo(0f, 0f)
                lineTo(s * 0.34f, 0f)
                quadraticTo(s * 0.18f, s * 0.18f, 0f, s * 0.34f)
                close()
            }
            drawPath(leaf, color = blue)
            drawCircle(color = gold, radius = s * 0.038f, center = Offset(s * 0.095f, s * 0.095f))
            drawArc(
                color = gold,
                startAngle = 0f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(-s * 0.26f, -s * 0.26f),
                size = Size(s * 0.52f, s * 0.52f),
                style = Stroke(width = s * 0.022f),
            )
        }
    }

    // Large circular golden halo ring
    drawCircle(color = emeraldDark, radius = s * 0.43f, center = c)
    drawCircle(color = gold, radius = s * 0.43f, center = c, style = Stroke(width = s * 0.042f))
    drawCircle(color = ivory, radius = s * 0.43f, center = c, style = Stroke(width = s * 0.01f))

    // 16 balanced petals (exact 4-fold rotational symmetry!)
    // Drawn in layered passes so no petal overlaps an adjacent petal asymmetrically.
    val petalCount = 16
    val petalPath = Path().apply {
        moveTo(c.x, c.y - s * 0.095f)
        cubicTo(
            c.x - s * 0.058f, c.y - s * 0.215f,
            c.x - s * 0.064f, c.y - s * 0.348f,
            c.x, c.y - s * 0.395f,
        )
        cubicTo(
            c.x + s * 0.064f, c.y - s * 0.348f,
            c.x + s * 0.058f, c.y - s * 0.215f,
            c.x, c.y - s * 0.095f,
        )
        close()
    }
    // Pass 1: all 16 petal outlines (clean uniform contour behind fills)
    for (i in 0 until petalCount) {
        rotate(i * (360f / petalCount), pivot = c) {
            drawPath(petalPath, color = emeraldDark, style = Stroke(width = s * 0.020f, join = StrokeJoin.Round))
        }
    }
    // Pass 2: all 16 ivory petal fills
    for (i in 0 until petalCount) {
        rotate(i * (360f / petalCount), pivot = c) {
            drawPath(petalPath, color = ivory)
        }
    }
    // Pass 3: alternating veins & beads repeating identically every 4 petals (90°)
    for (i in 0 until petalCount) {
        rotate(i * (360f / petalCount), pivot = c) {
            drawLine(
                color = if (i % 2 == 0) gold else blue,
                start = Offset(c.x, c.y - s * 0.155f),
                end = Offset(c.x, c.y - s * 0.312f),
                strokeWidth = s * 0.015f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = if (i % 2 == 0) blue else gold,
                radius = s * 0.016f,
                center = Offset(c.x, c.y - s * 0.342f),
            )
        }
    }

    // Deep-blue circular seed heart
    drawCircle(color = blue, radius = s * 0.132f, center = c)
    drawCircle(color = gold, radius = s * 0.132f, center = c, style = Stroke(width = s * 0.024f))
    drawCircle(color = ivory, radius = s * 0.066f, center = c)
    drawCircle(color = emerald, radius = s * 0.034f, center = c)
}

// ============================================================================
// 4. SAHARA STEPPED DIAMOND — Calm, monumental traditional lozenge on ivory
//    (Large restful geometric shapes, few details, totally distinct silhouette.)
// ============================================================================
private fun DrawScope.drawSaharaDiamond(s: Float) {
    val ivory = Color(0xFFFAF3E3)
    val emerald = Color(0xFF0E6B53)
    val blue = Color(0xFF123564)
    val ochre = Color(0xFFCC8222)
    val c = Offset(s / 2f, s / 2f)

    // Tranquil warm ivory ground
    drawRect(color = ivory, size = Size(s, s))

    // Four bold deep-blue corner triangles framing the grand central diamond
    val triLeg = s * 0.38f
    val cornerTris = listOf(
        Path().apply { moveTo(0f, 0f); lineTo(triLeg, 0f); lineTo(0f, triLeg); close() },
        Path().apply { moveTo(s, 0f); lineTo(s - triLeg, 0f); lineTo(s, triLeg); close() },
        Path().apply { moveTo(s, s); lineTo(s - triLeg, s); lineTo(s, s - triLeg); close() },
        Path().apply { moveTo(0f, s); lineTo(triLeg, s); lineTo(0f, s - triLeg); close() },
    )
    for (tri in cornerTris) {
        drawPath(tri, color = blue)
    }

    // Crisp ochre bevel line framing the four blue corner triangles
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(angle, pivot = c) {
            drawLine(
                color = ochre,
                start = Offset(0f, triLeg),
                end = Offset(triLeg, 0f),
                strokeWidth = s * 0.032f,
                cap = StrokeCap.Butt,
            )
            // Single serene ivory dot anchored inside each corner triangle
            drawCircle(
                color = ivory,
                radius = s * 0.036f,
                center = Offset(s * 0.115f, s * 0.115f),
            )
        }
    }

    // Monumental calm emerald central diamond spanning almost edge to edge
    drawPolygonDiamond(c, s * 0.42f, s * 0.42f, emerald)
    drawPolygonDiamondStroke(c, s * 0.42f, s * 0.42f, ochre, s * 0.044f)

    // Clean nested ivory diamond band inside (wide open breathing room)
    drawPolygonDiamondStroke(c, s * 0.285f, s * 0.285f, ivory, s * 0.026f)

    // Quiet deep-blue central square-lozenge heart
    drawPolygonDiamond(c, s * 0.155f, s * 0.155f, blue)
    drawPolygonDiamond(c, s * 0.068f, s * 0.068f, ochre)
}

// ============================================================================
// 5. FOUNTAIN COURTYARD — Orthogonal + blue water channels & corner 8-pt stars
//    (Replaced eye-like corner shapes with traditional small 8-point stars.)
// ============================================================================
private fun DrawScope.drawFountainCourtyard(s: Float) {
    val ivory = Color(0xFFF6EDD9)
    val emerald = Color(0xFF0E6A51)
    val emeraldLight = Color(0xFF1A8467)
    val waterBlue = Color(0xFF13447C)
    val waterBright = Color(0xFF2B6BB0)
    val ochre = Color(0xFFCB8221)
    val c = Offset(s / 2f, s / 2f)

    drawRect(color = ivory, size = Size(s, s))

    // Four lush emerald corner garden beds with crisp small 8-point zellige stars
    val gardenS = s * 0.305f
    val gardenInset = s * 0.045f
    val gardens = listOf(
        Offset(gardenInset, gardenInset),
        Offset(s - gardenInset - gardenS, gardenInset),
        Offset(s - gardenInset - gardenS, s - gardenInset - gardenS),
        Offset(gardenInset, s - gardenInset - gardenS),
    )
    for (tl in gardens) {
        drawRoundRect(
            color = emerald,
            topLeft = tl,
            size = Size(gardenS, gardenS),
            cornerRadius = CornerRadius(s * 0.025f, s * 0.025f),
        )
        drawRoundRect(
            color = ochre,
            topLeft = tl,
            size = Size(gardenS, gardenS),
            cornerRadius = CornerRadius(s * 0.025f, s * 0.025f),
            style = Stroke(width = s * 0.02f),
        )
        val gc = Offset(tl.x + gardenS / 2f, tl.y + gardenS / 2f)
        drawCircle(color = emeraldLight, radius = gardenS * 0.32f, center = gc)
        val cornerStar = buildStarPath(
            center = gc,
            outerR = gardenS * 0.285f,
            innerR = gardenS * 0.145f,
            points = 8,
        )
        drawPath(cornerStar, color = ivory)
        drawPath(cornerStar, color = ochre, style = Stroke(width = s * 0.008f, join = StrokeJoin.Miter))
        drawCircle(color = waterBlue, radius = gardenS * 0.085f, center = gc)
    }

    // Bold orthogonal + water channels reaching straight out to all 4 board edges
    // Clean ratios (s/6, s/36, s*4/15) avoid half-pixel edge shimmer across 90° rotations.
    val chW = s / 6f
    val curbW = s / 36f

    drawRect(color = ochre, topLeft = Offset(0f, c.y - chW / 2f - curbW), size = Size(s, chW + curbW * 2f))
    drawRect(color = ochre, topLeft = Offset(c.x - chW / 2f - curbW, 0f), size = Size(chW + curbW * 2f, s))

    drawRect(color = waterBlue, topLeft = Offset(0f, c.y - chW / 2f), size = Size(s, chW))
    drawRect(color = waterBlue, topLeft = Offset(c.x - chW / 2f, 0f), size = Size(chW, s))

    // Bright water centerlines & outward ripple chevrons cleanly clearing the central basin
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(angle, pivot = c) {
            drawLine(
                color = waterBright,
                start = Offset(c.x, c.y - s * 0.20f),
                end = Offset(c.x, 0f),
                strokeWidth = chW * 0.4f,
            )
            for (y in listOf(s * 0.09f, s * 0.20f, s * 0.31f)) {
                val chev = Path().apply {
                    moveTo(c.x - chW * 0.28f, y + s * 0.020f)
                    lineTo(c.x, y - s * 0.018f)
                    lineTo(c.x + chW * 0.28f, y + s * 0.020f)
                }
                drawPath(
                    chev,
                    color = ivory,
                    style = Stroke(width = s * 0.015f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }

    // Central stepped square fountain basin (exact integer-friendly centered square)
    val basin = s * (4f / 15f)
    drawRect(color = ochre, topLeft = Offset(c.x - basin / 2f, c.y - basin / 2f), size = Size(basin, basin))
    drawRect(
        color = ivory,
        topLeft = Offset(c.x - basin * 0.42f, c.y - basin * 0.42f),
        size = Size(basin * 0.84f, basin * 0.84f),
    )
    drawCircle(color = waterBlue, radius = s * 0.105f, center = c)
    drawCircle(color = waterBright, radius = s * 0.068f, center = c)
    val jetStar = buildStarPath(c, outerR = s * 0.056f, innerR = s * 0.026f, points = 8)
    drawPath(jetStar, color = ivory)
}

// ============================================================================
// 6. FEZ BROAD SALTIRE — Calm traditional diagonal X-bands on warm ochre
//    (Large simple shapes, warm ochre field, completely distinct X-silhouette.)
// ============================================================================
private fun DrawScope.drawFezSaltire(s: Float) {
    val ochre = Color(0xFFC47A20)
    val blue = Color(0xFF103466)
    val emerald = Color(0xFF0C6B52)
    val ivory = Color(0xFFFAF3E3)
    val c = Offset(s / 2f, s / 2f)

    // Warm sunlit ochre ground
    drawRect(color = ochre, size = Size(s, s))

    // Calm broad deep-blue diagonal saltire (X) bordered in crisp ivory
    val bandW = s * 0.21f
    val ivoryTrimW = s * 0.265f
    drawLine(color = ivory, start = Offset(0f, 0f), end = Offset(s, s), strokeWidth = ivoryTrimW, cap = StrokeCap.Square)
    drawLine(color = ivory, start = Offset(s, 0f), end = Offset(0f, s), strokeWidth = ivoryTrimW, cap = StrokeCap.Square)
    drawLine(color = blue, start = Offset(0f, 0f), end = Offset(s, s), strokeWidth = bandW, cap = StrokeCap.Square)
    drawLine(color = blue, start = Offset(s, 0f), end = Offset(0f, s), strokeWidth = bandW, cap = StrokeCap.Square)

    // Four quiet ivory arched half-medallions nestled in the N, E, S, W ochre bays
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(angle, pivot = c) {
            val archR = s * 0.145f
            drawArc(
                color = ivory,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(c.x - archR, -archR),
                size = Size(archR * 2f, archR * 2f),
            )
            val innerR = s * 0.088f
            drawArc(
                color = emerald,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(c.x - innerR, -innerR),
                size = Size(innerR * 2f, innerR * 2f),
            )
        }
    }

    // Large tranquil central emerald square framed in ivory
    val hub = s * 0.30f
    val hubTL = Offset(c.x - hub / 2f, c.y - hub / 2f)
    drawRect(color = emerald, topLeft = hubTL, size = Size(hub, hub))
    drawRect(color = ivory, topLeft = hubTL, size = Size(hub, hub), style = Stroke(width = s * 0.028f))

    // Single serene ivory lozenge with ochre heart at center
    drawPolygonDiamond(c, s * 0.095f, s * 0.095f, ivory)
    drawCircle(color = ochre, radius = s * 0.040f, center = c)
}

// ============================================================================
// Shared vector primitives
// ============================================================================
private fun DrawScope.drawPolygonDiamond(center: Offset, rx: Float, ry: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - ry)
        lineTo(center.x + rx, center.y)
        lineTo(center.x, center.y + ry)
        lineTo(center.x - rx, center.y)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawPolygonDiamondStroke(
    center: Offset,
    rx: Float,
    ry: Float,
    color: Color,
    strokeWidth: Float,
) {
    val path = Path().apply {
        moveTo(center.x, center.y - ry)
        lineTo(center.x + rx, center.y)
        lineTo(center.x, center.y + ry)
        lineTo(center.x - rx, center.y)
        close()
    }
    drawPath(path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Miter))
}

private fun buildStarPath(center: Offset, outerR: Float, innerR: Float, points: Int): Path {
    val path = Path()
    val total = points * 2
    for (i in 0 until total) {
        val angle = -PI / 2.0 + i * (PI / points)
        val r = if (i % 2 == 0) outerR else innerR
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
