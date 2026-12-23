package com.zellige.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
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
 * Pure Compose Canvas renderer for a single Zellige tile (no image assets).
 *
 * - If [kind.compositionPiece] is present (3x3 connected compositions), renders
 *   the exact clipped slice from [drawZelligeComposition] rotated clockwise.
 * - Otherwise (4x4 / 5x5 until their compositions are added), renders the
 *   standalone procedural geometric motif.
 *
 * [seamlessProgress] ranges from `0f` (normal tile borders/corners) to `1f`
 * (gaps and borders faded out for the solved seamless reveal).
 */
@Composable
fun ZelligeTile(
    kind: TileKind,
    rotationDegrees: Float,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    isFixedSymmetric: Boolean = false,
    isDropTarget: Boolean = false,
    isDraggedSource: Boolean = false,
    isTargetPreview: Boolean = false,
    seamlessProgress: Float = 0f,
) {
    val piece = kind.compositionPiece
    val palette = kind.palette.colors()
    val seamAlpha = (1f - seamlessProgress).coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val side = min(size.width, size.height)
        val cornerPx = if (piece != null) {
            side * 0.08f * seamAlpha
        } else {
            side * 0.12f * seamAlpha
        }

        val clipPath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                )
            )
        }

        if (piece != null) {
            val comp = piece.compositionId.toUiComposition()
            val fullSide = side * 3f
            withTransform({
                clipPath(clipPath)
                rotate(degrees = rotationDegrees, pivot = center)
                translate(left = -piece.sourceCol * side, top = -piece.sourceRow * side)
            }) {
                drawZelligeComposition(comp, fullSide)
            }

            if (seamAlpha > 0.01f && !isTargetPreview) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.24f * seamAlpha),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = maxOf(1.2f, side * 0.02f)),
                )
            } else if (seamAlpha > 0.01f && isTargetPreview) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.16f * seamAlpha),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = maxOf(0.8f, side * 0.018f)),
                )
            }
        } else {
            // Standalone procedural motif tile (4x4 / 5x5)
            drawRoundRect(
                color = palette.background,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
            )
            withTransform({
                clipPath(clipPath)
                rotate(degrees = rotationDegrees, pivot = center)
            }) {
                drawMotif(kind.motif, palette, side)
            }
            if (seamAlpha > 0.01f) {
                val rimStroke = if (isTargetPreview) maxOf(1f, side * 0.03f) else maxOf(1.5f, side * 0.035f)
                drawRoundRect(
                    color = palette.rim.copy(alpha = 0.72f * seamAlpha),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = rimStroke),
                )
            }
        }

        // Dim original cell faintly while its tile is being dragged
        if (isDraggedSource) {
            drawRoundRect(
                color = ZelligeColors.Ivory.copy(alpha = 0.45f),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
            )
        }

        // Subtle fixed marker for 4-fold symmetric tiles that never need rotating
        if (isFixedSymmetric && !isTargetPreview && !isLocked && seamAlpha > 0.2f) {
            drawFixedSymmetricMarker(side, alpha = seamAlpha * 0.75f)
        }

        // Bold drop-target highlight during drag-to-swap
        if (isDropTarget) {
            val selStroke = maxOf(4f, side * 0.085f)
            drawRoundRect(
                color = ZelligeColors.GoldBright.copy(alpha = 0.28f),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
            )
            drawRoundRect(
                color = ZelligeColors.GoldBright,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = selStroke),
            )
            drawRoundRect(
                color = ZelligeColors.DeepBlueDark,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = selStroke * 0.3f),
            )
        }

        // Subtle lock indicator for hinted tiles (fades out on seamless win reveal)
        if (isLocked && !isTargetPreview && seamAlpha > 0.05f) {
            val lockStroke = maxOf(2.5f, side * 0.06f)
            drawRoundRect(
                color = ZelligeColors.LockAmber.copy(alpha = seamAlpha),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = lockStroke),
            )
            drawLockBadge(side, alpha = seamAlpha)
        }
    }
}

private fun DrawScope.drawMotif(motif: TileMotif, p: PaletteColors, s: Float) {
    when (motif) {
        TileMotif.CORNER_PETAL -> drawCornerPetal(p, s)
        TileMotif.DIAGONAL_SPLIT -> drawDiagonalSplit(p, s)
        TileMotif.L_INTERLACE -> drawLInterlace(p, s)
        TileMotif.DIRECTIONAL_CHEVRON -> drawDirectionalChevron(p, s)
        TileMotif.TWIN_BAND -> drawTwinBand(p, s)
        TileMotif.HOURGLASS -> drawHourglass(p, s)
        TileMotif.DUAL_DIAMOND -> drawDualDiamond(p, s)
        TileMotif.EIGHT_STAR -> drawEightStar(p, s)
        TileMotif.CROSS_ROSETTE -> drawCrossRosette(p, s)
    }
}

private fun DrawScope.drawCornerPetal(p: PaletteColors, s: Float) {
    drawArc(
        color = p.primary,
        startAngle = 0f,
        sweepAngle = 90f,
        useCenter = true,
        topLeft = Offset(-s * 0.78f, -s * 0.78f),
        size = Size(s * 1.56f, s * 1.56f),
    )
    drawArc(
        color = p.accent,
        startAngle = 0f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = Offset(-s * 0.62f, -s * 0.62f),
        size = Size(s * 1.24f, s * 1.24f),
        style = Stroke(width = s * 0.085f),
    )
    drawCircle(color = p.accent, radius = s * 0.145f, center = Offset(s * 0.24f, s * 0.24f))
    drawCircle(color = p.primary, radius = s * 0.08f, center = Offset(s * 0.80f, s * 0.80f))
}

private fun DrawScope.drawDiagonalSplit(p: PaletteColors, s: Float) {
    val tri = Path().apply {
        moveTo(0f, 0f)
        lineTo(s, 0f)
        lineTo(0f, s)
        close()
    }
    drawPath(path = tri, color = p.primary)
    drawLine(
        color = p.accent,
        start = Offset(s * 0.02f, s * 0.98f),
        end = Offset(s * 0.98f, s * 0.02f),
        strokeWidth = s * 0.085f,
        cap = StrokeCap.Butt,
    )
    drawDiamond(Offset(s * 0.27f, s * 0.27f), s * 0.13f, s * 0.13f, p.accent)
}

private fun DrawScope.drawLInterlace(p: PaletteColors, s: Float) {
    val thickness = s * 0.30f
    drawRect(color = p.primary, topLeft = Offset(0f, 0f), size = Size(s, thickness))
    drawRect(color = p.primary, topLeft = Offset(0f, 0f), size = Size(thickness, s))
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
    drawDiamond(Offset(s * 0.68f, s * 0.68f), s * 0.18f, s * 0.18f, p.primary)
    drawDiamond(Offset(s * 0.68f, s * 0.68f), s * 0.08f, s * 0.08f, p.accent)
}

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
    val stem = Path().apply {
        moveTo(s * 0.50f, s * 0.52f)
        lineTo(s * 0.72f, s * 0.84f)
        lineTo(s * 0.50f, s * 0.74f)
        lineTo(s * 0.28f, s * 0.84f)
        close()
    }
    drawPath(path = stem, color = p.accent)
    drawCircle(color = p.accent, radius = s * 0.075f, center = Offset(s * 0.50f, s * 0.27f))
}

private fun DrawScope.drawTwinBand(p: PaletteColors, s: Float) {
    val bandWidth = s * 0.22f
    drawRect(color = p.primary, topLeft = Offset(s * 0.13f, 0f), size = Size(bandWidth, s))
    drawRect(color = p.primary, topLeft = Offset(s * 0.65f, 0f), size = Size(bandWidth, s))
    drawRect(color = p.accent, topLeft = Offset(s * 0.455f, s * 0.12f), size = Size(s * 0.09f, s * 0.76f))
}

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
    drawCircle(color = p.accent, radius = s * 0.11f, center = Offset(s * 0.50f, s * 0.50f))
    drawRect(color = p.accent, topLeft = Offset(s * 0.38f, 0f), size = Size(s * 0.24f, s * 0.09f))
    drawRect(color = p.accent, topLeft = Offset(s * 0.38f, s * 0.91f), size = Size(s * 0.24f, s * 0.09f))
}

private fun DrawScope.drawDualDiamond(p: PaletteColors, s: Float) {
    drawDiamond(Offset(s * 0.50f, s * 0.50f), s * 0.28f, s * 0.45f, p.primary)
    drawLine(
        color = p.accent,
        start = Offset(s * 0.08f, s * 0.50f),
        end = Offset(s * 0.92f, s * 0.50f),
        strokeWidth = s * 0.08f,
        cap = StrokeCap.Round,
    )
    drawDiamond(Offset(s * 0.50f, s * 0.50f), s * 0.10f, s * 0.18f, p.accent)
}

private fun DrawScope.drawEightStar(p: PaletteColors, s: Float) {
    val sq = s * 0.54f
    val topLeft = Offset((s - sq) / 2f, (s - sq) / 2f)
    drawRect(color = p.primary, topLeft = topLeft, size = Size(sq, sq))
    rotate(degrees = 45f, pivot = Offset(s / 2f, s / 2f)) {
        drawRect(color = p.primary, topLeft = topLeft, size = Size(sq, sq))
    }
    drawCircle(color = p.accent, radius = s * 0.15f, center = Offset(s / 2f, s / 2f))
    drawCircle(color = p.background, radius = s * 0.06f, center = Offset(s / 2f, s / 2f))
}

private fun DrawScope.drawCrossRosette(p: PaletteColors, s: Float) {
    val c = Offset(s / 2f, s / 2f)
    for (angle in listOf(0f, 90f, 180f, 270f)) {
        rotate(degrees = angle, pivot = c) {
            drawDiamond(Offset(s * 0.50f, s * 0.25f), s * 0.135f, s * 0.19f, p.primary)
        }
    }
    drawCircle(color = p.accent, radius = s * 0.145f, center = c)
    drawDiamond(c, s * 0.075f, s * 0.075f, p.background)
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

/** Subtle brass corner rivet signifying a 4-fold symmetric tile that stays fixed. */
private fun DrawScope.drawFixedSymmetricMarker(s: Float, alpha: Float) {
    val r = maxOf(2.5f, s * 0.048f)
    val inset = r * 2.1f
    val centers = listOf(
        Offset(inset, inset),
        Offset(s - inset, inset),
        Offset(s - inset, s - inset),
        Offset(inset, s - inset),
    )
    for (pt in centers) {
        drawCircle(color = ZelligeColors.DeepBlueDark.copy(alpha = 0.55f * alpha), radius = r * 1.25f, center = pt)
        drawCircle(color = ZelligeColors.Ivory.copy(alpha = alpha), radius = r * 0.72f, center = pt)
    }
}

/** Tiny corner padlock badge drawn with Canvas primitives on hint-locked tiles. */
private fun DrawScope.drawLockBadge(s: Float, alpha: Float) {
    val badgeR = s * 0.14f
    val cx = s - badgeR * 1.15f
    val cy = badgeR * 1.15f
    drawCircle(color = ZelligeColors.LockAmber.copy(alpha = alpha), radius = badgeR, center = Offset(cx, cy))
    val bodyW = badgeR * 0.96f
    val bodyH = badgeR * 0.72f
    drawRoundRect(
        color = ZelligeColors.DeepBlueDark.copy(alpha = alpha),
        topLeft = Offset(cx - bodyW / 2f, cy - bodyH * 0.15f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(badgeR * 0.18f, badgeR * 0.18f),
    )
    drawArc(
        color = ZelligeColors.DeepBlueDark.copy(alpha = alpha),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - bodyW * 0.30f, cy - bodyH * 0.80f),
        size = Size(bodyW * 0.60f, bodyH * 0.90f),
        style = Stroke(width = maxOf(1.5f, badgeR * 0.22f)),
    )
}
