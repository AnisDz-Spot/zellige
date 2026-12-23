package com.zellige.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.zellige.core.model.TileKind
import com.zellige.core.model.TileMotif
import com.zellige.core.model.TilePalette
import com.zellige.ui.theme.ZelligeColors
import kotlin.math.min

private data class PaletteColors(
    val background: Color,
    val primary: Color,
    val accent: Color,
    val rim: Color,
)

private fun TilePalette.colors(): PaletteColors = when (this) {
    TilePalette.BLUE_GOLD -> PaletteColors(
        background = ZelligeColors.DeepBlue,
        primary = Color(0xFFE0A334),
        accent = ZelligeColors.Ivory,
        rim = Color(0xFF0A1F3E),
    )
    TilePalette.EMERALD_IVORY -> PaletteColors(
        background = ZelligeColors.Emerald,
        primary = ZelligeColors.Ivory,
        accent = Color(0xFFE0A230),
        rim = Color(0xFF064030),
    )
    TilePalette.OCHRE_BLUE -> PaletteColors(
        background = Color(0xFFC97E1F),
        primary = ZelligeColors.DeepBlue,
        accent = ZelligeColors.Ivory,
        rim = Color(0xFF7D4709),
    )
    TilePalette.EMERALD_GOLD -> PaletteColors(
        background = Color(0xFFF4E9D1),
        primary = ZelligeColors.Emerald,
        accent = Color(0xFFCE841F),
        rim = Color(0xFFC4AE86),
    )
}

/**
 * Pure Compose Canvas renderer for a single Zellige tile.
 * Draws crisp vector motifs with no image assets.
 *
 * [rotationDegrees] is applied clockwise around the tile center so callers
 * can pass animated cumulative angles (e.g., 0f -> 90f -> 180f -> 270f -> 360f).
 */
@Composable
fun ZelligeTile(
    kind: TileKind,
    rotationDegrees: Float,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    isSelected: Boolean = false,
    isTargetPreview: Boolean = false,
) {
    val palette = kind.palette.colors()
    Canvas(modifier = modifier) {
        val side = min(size.width, size.height)
        val cornerPx = side * 0.12f

        // Base glazed tile surface
        drawRoundRect(
            color = palette.background,
            cornerRadius = CornerRadius(cornerPx, cornerPx),
        )

        // Inner geometric motif rotated smoothly clockwise
        withTransform({
            clipPath(
                Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                        )
                    )
                }
            )
            rotate(degrees = rotationDegrees, pivot = center)
        }) {
            drawMotif(kind.motif, palette, side)
        }

        // Crisp ceramic rim
        val rimStroke = if (isTargetPreview) maxOf(1f, side * 0.03f) else maxOf(1.5f, side * 0.035f)
        drawRoundRect(
            color = palette.rim.copy(alpha = 0.72f),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = rimStroke),
        )

        // Subtle selection frame for swap mode
        if (isSelected) {
            val selStroke = maxOf(3f, side * 0.075f)
            drawRoundRect(
                color = ZelligeColors.GoldBright,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = selStroke),
            )
            drawRoundRect(
                color = ZelligeColors.DeepBlueDark,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = selStroke * 0.35f),
            )
        }

        // Subtle lock indicator for hinted tiles (not drawn on target previews)
        if (isLocked && !isTargetPreview) {
            val lockStroke = maxOf(2.5f, side * 0.06f)
            drawRoundRect(
                color = ZelligeColors.LockAmber,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = lockStroke),
            )
            drawLockBadge(side)
        }
    }
}

private fun DrawScope.drawMotif(motif: TileMotif, p: PaletteColors, s: Float) {
    when (motif) {
        // ---- Asymmetric (period 4) — unmistakable in every 90° orientation ----
        TileMotif.CORNER_PETAL -> drawCornerPetal(p, s)
        TileMotif.DIAGONAL_SPLIT -> drawDiagonalSplit(p, s)
        TileMotif.L_INTERLACE -> drawLInterlace(p, s)
        TileMotif.DIRECTIONAL_CHEVRON -> drawDirectionalChevron(p, s)

        // ---- 2-fold symmetric (period 2) — horizontal vs vertical ----
        TileMotif.TWIN_BAND -> drawTwinBand(p, s)
        TileMotif.HOURGLASS -> drawHourglass(p, s)
        TileMotif.DUAL_DIAMOND -> drawDualDiamond(p, s)

        // ---- 4-fold symmetric (period 1) — identical at all 90° turns ----
        TileMotif.EIGHT_STAR -> drawEightStar(p, s)
        TileMotif.CROSS_ROSETTE -> drawCrossRosette(p, s)
    }
}

/** Bold quarter-fan anchored in the TOP-LEFT corner with a bright corner pearl. */
private fun DrawScope.drawCornerPetal(p: PaletteColors, s: Float) {
    drawArc(
        color = p.primary,
        startAngle = 0f,
        sweepAngle = 90f,
        useCenter = true,
        topLeft = Offset(-s * 0.78f, -s * 0.78f),
        size = Size(s * 1.56f, s * 1.56f),
    )
    // Contrasting sweeping rib along the arc edge
    drawArc(
        color = p.accent,
        startAngle = 0f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = Offset(-s * 0.62f, -s * 0.62f),
        size = Size(s * 1.24f, s * 1.24f),
        style = Stroke(width = s * 0.085f),
    )
    // Bright pearl strictly in top-left quadrant
    drawCircle(
        color = p.accent,
        radius = s * 0.145f,
        center = Offset(s * 0.24f, s * 0.24f),
    )
    // Small contrasting pip in bottom-right corner
    drawCircle(
        color = p.primary,
        radius = s * 0.08f,
        center = Offset(s * 0.80f, s * 0.80f),
    )
}

/** Diagonal half-fill (top-left solid) with crisp stripe and top-left pip. */
private fun DrawScope.drawDiagonalSplit(p: PaletteColors, s: Float) {
    val tri = Path().apply {
        moveTo(0f, 0f)
        lineTo(s, 0f)
        lineTo(0f, s)
        close()
    }
    drawPath(path = tri, color = p.primary)

    // Bold accent band along the diagonal
    drawLine(
        color = p.accent,
        start = Offset(s * 0.02f, s * 0.98f),
        end = Offset(s * 0.98f, s * 0.02f),
        strokeWidth = s * 0.085f,
        cap = StrokeCap.Butt,
    )

    // Top-left anchor diamond
    drawDiamond(
        center = Offset(s * 0.27f, s * 0.27f),
        rx = s * 0.13f,
        ry = s * 0.13f,
        color = p.accent,
    )
}

/** Thick architectural L-frame along TOP and LEFT edges, plus bottom-right gem. */
private fun DrawScope.drawLInterlace(p: PaletteColors, s: Float) {
    val thickness = s * 0.30f
    // Top bar
    drawRect(
        color = p.primary,
        topLeft = Offset(0f, 0f),
        size = Size(s, thickness),
    )
    // Left bar
    drawRect(
        color = p.primary,
        topLeft = Offset(0f, 0f),
        size = Size(thickness, s),
    )
    // Inner accent L-line
    val inset = thickness * 0.50f
    drawLine(
        color = p.accent,
        start = Offset(inset, s * 0.86f),
        end = Offset(inset, inset),
        strokeWidth = s * 0.065f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = p.accent,
        start = Offset(inset, inset),
        end = Offset(s * 0.86f, inset),
        strokeWidth = s * 0.065f,
        cap = StrokeCap.Round,
    )
    // Opposite bottom-right gem
    drawDiamond(
        center = Offset(s * 0.68f, s * 0.68f),
        rx = s * 0.18f,
        ry = s * 0.18f,
        color = p.primary,
    )
    drawDiamond(
        center = Offset(s * 0.68f, s * 0.68f),
        rx = s * 0.08f,
        ry = s * 0.08f,
        color = p.accent,
    )
}

/** Bold geometric chevron/arrow pointing strictly UP (12 o'clock). */
private fun DrawScope.drawDirectionalChevron(p: PaletteColors, s: Float) {
    val chevron = Path().apply {
        moveTo(s * 0.50f, s * 0.10f)
        lineTo(s * 0.88f, s * 0.62f)
        lineTo(s * 0.68f, s * 0.62f)
        lineTo(s * 0.50f, s * 0.37f)
        lineTo(s * 0.32f, s * 0.62f)
        lineTo(s * 0.12f, s * 0.62f)
        close()
    }
    drawPath(path = chevron, color = p.primary)

    // Secondary lower chevron bar to reinforce direction
    val stem = Path().apply {
        moveTo(s * 0.50f, s * 0.52f)
        lineTo(s * 0.72f, s * 0.84f)
        lineTo(s * 0.50f, s * 0.74f)
        lineTo(s * 0.28f, s * 0.84f)
        close()
    }
    drawPath(path = stem, color = p.accent)

    // Tip pip right below apex
    drawCircle(
        color = p.accent,
        radius = s * 0.075f,
        center = Offset(s * 0.50f, s * 0.27f),
    )
}

/** Two parallel vertical bands with a slim center bar (2-fold symmetry). */
private fun DrawScope.drawTwinBand(p: PaletteColors, s: Float) {
    val bandWidth = s * 0.22f
    drawRect(
        color = p.primary,
        topLeft = Offset(s * 0.13f, 0f),
        size = Size(bandWidth, s),
    )
    drawRect(
        color = p.primary,
        topLeft = Offset(s * 0.65f, 0f),
        size = Size(bandWidth, s),
    )
    drawRect(
        color = p.accent,
        topLeft = Offset(s * 0.455f, s * 0.12f),
        size = Size(s * 0.09f, s * 0.76f),
    )
}

/** Vertical hourglass (top & bottom triangles meeting at center, 2-fold symmetry). */
private fun DrawScope.drawHourglass(p: PaletteColors, s: Float) {
    val top = Path().apply {
        moveTo(s * 0.12f, 0f)
        lineTo(s * 0.88f, 0f)
        lineTo(s * 0.50f, s * 0.50f)
        close()
    }
    val bottom = Path().apply {
        moveTo(s * 0.12f, s)
        lineTo(s * 0.88f, s)
        lineTo(s * 0.50f, s * 0.50f)
        close()
    }
    drawPath(path = top, color = p.primary)
    drawPath(path = bottom, color = p.primary)

    drawCircle(
        color = p.accent,
        radius = s * 0.11f,
        center = Offset(s * 0.50f, s * 0.50f),
    )
    // Edge notch accents to emphasize vertical axis
    drawRect(
        color = p.accent,
        topLeft = Offset(s * 0.38f, 0f),
        size = Size(s * 0.24f, s * 0.09f),
    )
    drawRect(
        color = p.accent,
        topLeft = Offset(s * 0.38f, s * 0.91f),
        size = Size(s * 0.24f, s * 0.09f),
    )
}

/** Tall vertical diamond with a crisp horizontal waist (2-fold symmetry). */
private fun DrawScope.drawDualDiamond(p: PaletteColors, s: Float) {
    drawDiamond(
        center = Offset(s * 0.50f, s * 0.50f),
        rx = s * 0.28f,
        ry = s * 0.45f,
        color = p.primary,
    )
    drawLine(
        color = p.accent,
        start = Offset(s * 0.08f, s * 0.50f),
        end = Offset(s * 0.92f, s * 0.50f),
        strokeWidth = s * 0.08f,
        cap = StrokeCap.Round,
    )
    drawDiamond(
        center = Offset(s * 0.50f, s * 0.50f),
        rx = s * 0.10f,
        ry = s * 0.18f,
        color = p.accent,
    )
}

/** Classic 8-pointed Maghrebi Rub el Hizb star (4-fold symmetry). */
private fun DrawScope.drawEightStar(p: PaletteColors, s: Float) {
    val sq = s * 0.54f
    val topLeft = Offset((s - sq) / 2f, (s - sq) / 2f)
    drawRect(
        color = p.primary,
        topLeft = topLeft,
        size = Size(sq, sq),
    )
    rotate(degrees = 45f, pivot = Offset(s / 2f, s / 2f)) {
        drawRect(
            color = p.primary,
            topLeft = topLeft,
            size = Size(sq, sq),
        )
    }
    drawCircle(
        color = p.accent,
        radius = s * 0.15f,
        center = Offset(s / 2f, s / 2f),
    )
    drawCircle(
        color = p.background,
        radius = s * 0.06f,
        center = Offset(s / 2f, s / 2f),
    )
}

/** Symmetric 4-petal rosette pointing toward all 4 edges (4-fold symmetry). */
private fun DrawScope.drawCrossRosette(p: PaletteColors, s: Float) {
    val c = Offset(s / 2f, s / 2f)
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(degrees = angle, pivot = c) {
            drawDiamond(
                center = Offset(s * 0.50f, s * 0.25f),
                rx = s * 0.135f,
                ry = s * 0.19f,
                color = p.primary,
            )
        }
    }
    drawCircle(
        color = p.accent,
        radius = s * 0.145f,
        center = c,
    )
    drawDiamond(
        center = c,
        rx = s * 0.075f,
        ry = s * 0.075f,
        color = p.background,
    )
}

private fun DrawScope.drawDiamond(center: Offset, rx: Float, ry: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - ry)
        lineTo(center.x + rx, center.y)
        lineTo(center.x, center.y + ry)
        lineTo(center.x - rx, center.y)
        close()
    }
    drawPath(path = path, color = color)
}

/** Tiny corner padlock badge drawn with Canvas primitives on hint-locked tiles. */
private fun DrawScope.drawLockBadge(s: Float) {
    val badgeR = s * 0.14f
    val cx = s - badgeR * 1.15f
    val cy = badgeR * 1.15f
    drawCircle(
        color = ZelligeColors.LockAmber,
        radius = badgeR,
        center = Offset(cx, cy),
    )
    val bodyW = badgeR * 0.96f
    val bodyH = badgeR * 0.72f
    drawRoundRect(
        color = ZelligeColors.DeepBlueDark,
        topLeft = Offset(cx - bodyW / 2f, cy - bodyH * 0.15f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(badgeR * 0.18f, badgeR * 0.18f),
    )
    drawArc(
        color = ZelligeColors.DeepBlueDark,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - bodyW * 0.30f, cy - bodyH * 0.80f),
        size = Size(bodyW * 0.60f, bodyH * 0.90f),
        style = Stroke(width = maxOf(1.5f, badgeR * 0.22f)),
    )
}
