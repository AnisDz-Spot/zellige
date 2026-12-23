package com.zellige.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.zellige.BuildConfig
import com.zellige.R
import com.zellige.core.model.Board
import com.zellige.core.model.GameSessionState
import com.zellige.ui.canvas.ZelligeTile
import com.zellige.ui.canvas.toUiComposition
import com.zellige.ui.theme.ZelligeColors
import com.zellige.ui.vm.GameUiState
import com.zellige.ui.vm.GameViewModel
import com.zellige.ui.vm.TutorialHint
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameScreen(
    uiState: GameUiState,
    onTileTapped: (Int) -> Unit,
    onSwapTiles: (Int, Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onHint: () -> Unit,
    onSelectDebugLevel: (Int) -> Unit,
    onOpenGallery: () -> Unit = {},
) {
    // Win reveal choreography: fade gaps out to 0 -> admire full seamless art -> show stars dialog.
    val seamlessProgress by animateFloatAsState(
        targetValue = if (uiState.isSolved) 1f else 0f,
        animationSpec = tween(durationMillis = if (uiState.isSolved) 700 else 180, easing = FastOutSlowInEasing),
        label = "win_seamless_reveal",
    )

    var showWinDialog by remember(uiState.boardGeneration, uiState.isSolved) { mutableStateOf(false) }
    LaunchedEffect(uiState.isSolved, uiState.boardGeneration) {
        if (uiState.isSolved) {
            delay(1150L)
            showWinDialog = true
        } else {
            showWinDialog = false
        }
    }

    val groutColor = uiState.session.puzzle.target.cells.firstOrNull()
        ?.kind?.compositionPiece?.compositionId?.toUiComposition()?.groutColor
        ?: ZelligeColors.Grout

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(ZelligeColors.Ivory)
            .systemBarsPadding(),
        color = ZelligeColors.Ivory,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HeaderBar(uiState = uiState)

            if (BuildConfig.DEBUG) {
                Spacer(modifier = Modifier.height(6.dp))
                DebugLevelPicker(
                    selectedLevel = uiState.levelNumber,
                    onSelectLevel = onSelectDebugLevel,
                    onOpenGallery = onOpenGallery,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Responsive area: target pattern ABOVE the interactive board, both always visible.
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val availH = maxHeight
                val availW = maxWidth
                val labelAndGap = 42.dp

                val targetSide = min(availW * 0.48f, (availH - labelAndGap) * 0.30f)
                    .coerceAtLeast(96.dp)
                    .coerceAtMost(170.dp)
                val boardSide = min(availW, availH - targetSide - labelAndGap)
                    .coerceAtLeast(180.dp)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.target_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = ZelligeColors.DeepBlue,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        TargetBoardPreview(
                            board = uiState.session.puzzle.target,
                            groutColor = groutColor,
                            boardSizeDp = targetSide,
                        )
                    }

                    key(uiState.boardGeneration) {
                        PlayableBoard(
                            session = uiState.session,
                            visualRotationSteps = uiState.visualRotationSteps,
                            swapsEnabled = uiState.swapsEnabled,
                            isSolved = uiState.isSolved,
                            seamlessProgress = seamlessProgress,
                            groutColor = groutColor,
                            boardSizeDp = boardSide,
                            activeTutorial = uiState.activeTutorial,
                            onTileTapped = onTileTapped,
                            onSwapTiles = onSwapTiles,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            ModeHintBanner(uiState = uiState)

            Spacer(modifier = Modifier.height(8.dp))

            ActionControlsRow(
                uiState = uiState,
                onUndo = onUndo,
                onRestart = onRestart,
                onHint = onHint,
            )
        }
    }

    if (showWinDialog && uiState.isSolved) {
        WinDialog(
            uiState = uiState,
            onReplay = onRestart,
            onNextDebugLevel = if (BuildConfig.DEBUG) {
                {
                    val list = GameViewModel.DEBUG_LEVELS
                    val idx = list.indexOf(uiState.levelNumber)
                    val next = list[(idx + 1) % list.size]
                    onSelectDebugLevel(next)
                }
            } else null,
        )
    }
}

@Composable
private fun HeaderBar(uiState: GameUiState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZelligeColors.WarmBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = ZelligeColors.DeepBlue,
                )
                Text(
                    text = stringResource(
                        R.string.level_badge,
                        uiState.levelNumber,
                        uiState.boardSize,
                        uiState.boardSize,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = ZelligeColors.MutedInk,
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                StarsRow(
                    filledStars = if (uiState.isSolved) uiState.earnedStars else uiState.projectedStars,
                    starSize = 20.dp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.moves_par, uiState.moves, uiState.parMoves),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (uiState.moves <= uiState.parMoves) {
                        ZelligeColors.EmeraldDark
                    } else {
                        ZelligeColors.Ochre
                    },
                )
            }
        }
    }
}

@Composable
private fun DebugLevelPicker(
    selectedLevel: Int,
    onSelectLevel: (Int) -> Unit,
    onOpenGallery: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.debug_label),
            style = MaterialTheme.typography.labelSmall,
            color = ZelligeColors.MutedInk,
            modifier = Modifier.padding(end = 4.dp),
        )
        GameViewModel.DEBUG_LEVELS.forEach { level ->
            FilterChip(
                selected = selectedLevel == level,
                onClick = { onSelectLevel(level) },
                label = {
                    Text(
                        text = level.toString(),
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ZelligeColors.DeepBlue,
                    selectedLabelColor = ZelligeColors.Ivory,
                    containerColor = ZelligeColors.SandSurface,
                    labelColor = ZelligeColors.DeepBlue,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedLevel == level,
                    borderColor = ZelligeColors.WarmBorder,
                    selectedBorderColor = ZelligeColors.DeepBlue,
                ),
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .height(30.dp),
            )
        }
        FilterChip(
            selected = false,
            onClick = onOpenGallery,
            label = {
                Text(
                    text = stringResource(R.string.action_gallery),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = ZelligeColors.Ochre,
                labelColor = ZelligeColors.Ivory,
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = false,
                borderColor = ZelligeColors.Ochre,
                selectedBorderColor = ZelligeColors.Ochre,
            ),
            modifier = Modifier
                .padding(start = 4.dp)
                .height(30.dp),
        )
    }
}

@Composable
private fun TargetBoardPreview(
    board: Board,
    groutColor: Color,
    boardSizeDp: Dp,
) {
    val isConnected = board.cells.firstOrNull()?.kind?.compositionPiece != null
    val gap = if (isConnected) 0.dp else when (board.size) {
        3 -> 3.dp
        4 -> 2.5.dp
        else -> 2.dp
    }
    Box(
        modifier = Modifier
            .size(boardSizeDp)
            .clip(RoundedCornerShape(12.dp))
            .background(groutColor)
            .border(1.5.dp, ZelligeColors.DeepBlue.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(if (isConnected) 0.dp else gap + 2.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            for (row in 0 until board.size) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    for (col in 0 until board.size) {
                        val tile = board[row, col]
                        ZelligeTile(
                            kind = tile.kind,
                            rotationDegrees = tile.normalizedRotation * 90f,
                            isTargetPreview = true,
                            seamlessProgress = if (isConnected) 1f else 0f,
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

@Composable
private fun PlayableBoard(
    session: GameSessionState,
    visualRotationSteps: List<Int>,
    swapsEnabled: Boolean,
    isSolved: Boolean,
    seamlessProgress: Float,
    groutColor: Color,
    boardSizeDp: Dp,
    activeTutorial: TutorialHint?,
    onTileTapped: (Int) -> Unit,
    onSwapTiles: (Int, Int) -> Unit,
) {
    val board = session.board
    val size = board.size
    val density = LocalDensity.current
    val baseGapDp = when (size) {
        3 -> 6.dp
        4 -> 5.dp
        else -> 3.5.dp
    }
    val basePadDp = baseGapDp + 2.dp
    val seamScale = (1f - seamlessProgress).coerceIn(0f, 1f)
    val animatedGapDp = baseGapDp * seamScale
    val animatedPadDp = basePadDp * seamScale

    val boardPx = with(density) { boardSizeDp.toPx() }
    val padPx = with(density) { animatedPadDp.toPx() }
    val gapPx = with(density) { animatedGapDp.toPx() }
    val innerPx = (boardPx - padPx * 2f).coerceAtLeast(1f)
    val tilePx = ((innerPx - gapPx * (size - 1)) / size).coerceAtLeast(1f)
    val dragThresholdPx = with(density) { 12.dp.toPx() }

    // Drag gesture state
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragFingerOffset by remember { mutableStateOf(Offset.Zero) }
    var dropTargetIndex by remember { mutableStateOf<Int?>(null) }

    val latestSession by rememberUpdatedState(session)
    val latestSwapsEnabled by rememberUpdatedState(swapsEnabled)
    val latestIsSolved by rememberUpdatedState(isSolved)
    val latestOnTap by rememberUpdatedState(onTileTapped)
    val latestOnSwap by rememberUpdatedState(onSwapTiles)
    val latestTilePx by rememberUpdatedState(tilePx)
    val latestPadPx by rememberUpdatedState(padPx)
    val latestGapPx by rememberUpdatedState(gapPx)

    fun hitTest(pos: Offset): Int? {
        val localX = pos.x - latestPadPx
        val localY = pos.y - latestPadPx
        val stride = latestTilePx + latestGapPx
        if (localX < 0f || localY < 0f) return null
        val col = (localX / stride).toInt()
        val row = (localY / stride).toInt()
        if (row !in 0 until size || col !in 0 until size) return null
        return row * size + col
    }

    fun cellCenter(index: Int): Offset {
        val r = index / size
        val c = index % size
        val stride = tilePx + gapPx
        return Offset(
            x = padPx + c * stride + tilePx / 2f,
            y = padPx + r * stride + tilePx / 2f,
        )
    }

    Box(
        modifier = Modifier
            .size(boardSizeDp)
            .clip(RoundedCornerShape(14.dp))
            .background(groutColor)
            .border(
                width = 2.dp,
                color = if (isSolved) ZelligeColors.GoldBright else ZelligeColors.WarmBorder,
                shape = RoundedCornerShape(14.dp),
            )
            .pointerInput(size, latestSwapsEnabled) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (latestIsSolved) return@awaitEachGesture
                    val startIndex = hitTest(down.position) ?: return@awaitEachGesture

                    val locked = startIndex in latestSession.lockedIndices
                    var movedBeyondThreshold = false
                    var totalDrag = Offset.Zero
                    var currentPos = down.position
                    val canDrag = latestSwapsEnabled && !locked

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        currentPos = change.position
                        totalDrag += delta
                        if (canDrag && !movedBeyondThreshold && totalDrag.getDistance() > dragThresholdPx) {
                            movedBeyondThreshold = true
                            draggedIndex = startIndex
                        }
                        if (movedBeyondThreshold) {
                            dragFingerOffset = currentPos
                            val hover = hitTest(currentPos)
                            dropTargetIndex = if (
                                hover != null &&
                                hover != startIndex &&
                                hover !in latestSession.lockedIndices
                            ) {
                                hover
                            } else {
                                null
                            }
                            change.consume()
                        }
                    }

                    if (movedBeyondThreshold) {
                        val target = dropTargetIndex
                        draggedIndex = null
                        dropTargetIndex = null
                        if (target != null && target != startIndex) {
                            latestOnSwap(startIndex, target)
                        }
                    } else if (!locked) {
                        latestOnTap(startIndex)
                    }
                }
            },
    ) {
        // Static grid tiles positioned precisely according to animated gap/pad
        for (row in 0 until size) {
            for (col in 0 until size) {
                val index = row * size + col
                val tile = board.cells[index]
                val stepCount = visualRotationSteps.getOrElse(index) { tile.normalizedRotation }
                val animatedAngle by animateFloatAsState(
                    targetValue = stepCount * 90f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "tile_rot_$index",
                )
                val xPx = padPx + col * (tilePx + gapPx)
                val yPx = padPx + row * (tilePx + gapPx)
                val tileDp = with(density) { tilePx.toDp() }

                ZelligeTile(
                    kind = tile.kind,
                    rotationDegrees = animatedAngle,
                    isLocked = index in session.lockedIndices,
                    isFixedSymmetric = session.isFixedSymmetric(index),
                    isDropTarget = index == dropTargetIndex,
                    isDraggedSource = index == draggedIndex,
                    seamlessProgress = seamlessProgress,
                    modifier = Modifier
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .size(tileDp),
                )
            }
        }

        // Floating dragged tile following the player's finger
        val activeDrag = draggedIndex
        if (activeDrag != null && activeDrag in board.cells.indices) {
            val tile = board.cells[activeDrag]
            val stepCount = visualRotationSteps.getOrElse(activeDrag) { tile.normalizedRotation }
            val tileDp = with(density) { tilePx.toDp() }
            val drawX = dragFingerOffset.x - tilePx / 2f
            val drawY = dragFingerOffset.y - tilePx / 2f

            Box(
                modifier = Modifier
                    .zIndex(10f)
                    .offset { IntOffset(drawX.roundToInt(), drawY.roundToInt()) }
                    .size(tileDp)
                    .graphicsLayer {
                        scaleX = 1.09f
                        scaleY = 1.09f
                    }
                    .shadow(elevation = 10.dp, shape = RoundedCornerShape(8.dp)),
            ) {
                ZelligeTile(
                    kind = tile.kind,
                    rotationDegrees = stepCount * 90f,
                    isFixedSymmetric = session.isFixedSymmetric(activeDrag),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Animated tutorial pointer directly over a wrong tile (Level 1 tap / Level 11 drag)
        if (activeTutorial != null && !isSolved && draggedIndex == null) {
            TutorialFingerOverlay(
                tutorial = activeTutorial,
                tilePx = tilePx,
                cellCenter = ::cellCenter,
            )
        }
    }
}

@Composable
private fun TutorialFingerOverlay(
    tutorial: TutorialHint,
    tilePx: Float,
    cellCenter: (Int) -> Offset,
) {
    val transition = rememberInfiniteTransition(label = "tutorial_finger")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (tutorial) {
                    is TutorialHint.TapToRotate -> 1100
                    is TutorialHint.DragToSwap -> 1700
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "finger_progress",
    )

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f),
    ) {
        when (tutorial) {
            is TutorialHint.TapToRotate -> {
                val center = cellCenter(tutorial.targetIndex)
                // Gentle pulsing highlight ring around the wrong tile
                val pulse = if (progress < 0.5f) progress * 2f else (1f - progress) * 2f
                drawCircle(
                    color = ZelligeColors.GoldBright.copy(alpha = 0.25f + 0.55f * (1f - pulse)),
                    radius = tilePx * (0.28f + 0.16f * pulse),
                    center = center,
                    style = Stroke(width = 4.dp.toPx()),
                )
                // Tap press bobbing offset
                val bob = sin(progress * PI.toFloat() * 2f) * tilePx * 0.06f
                drawPointerHand(
                    tip = Offset(center.x + tilePx * 0.04f, center.y + tilePx * 0.06f + bob),
                    scale = (tilePx / 110f).coerceIn(0.65f, 1.1f),
                )
            }
            is TutorialHint.DragToSwap -> {
                val from = cellCenter(tutorial.fromIndex)
                val to = cellCenter(tutorial.toIndex)
                val moveT = ((progress - 0.15f) / 0.65f).coerceIn(0f, 1f)
                val eased = FastOutSlowInEasing.transform(moveT)
                val tip = Offset(
                    x = from.x + (to.x - from.x) * eased,
                    y = from.y + (to.y - from.y) * eased,
                )
                // Soft dashed guide arrow between wrong tile and target slot
                drawLine(
                    color = ZelligeColors.GoldBright.copy(alpha = 0.85f),
                    start = from,
                    end = to,
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = ZelligeColors.GoldBright,
                    radius = 7.dp.toPx(),
                    center = to,
                )
                drawPointerHand(
                    tip = tip,
                    scale = (tilePx / 110f).coerceIn(0.65f, 1.1f),
                )
            }
        }
    }
}

/** Clean Canvas-drawn pointing finger anchored at [tip]. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPointerHand(
    tip: Offset,
    scale: Float,
) {
    val u = 22f * scale
    // Shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.28f),
        radius = u * 0.72f,
        center = Offset(tip.x + u * 0.22f, tip.y + u * 0.82f),
    )
    // Index finger + palm silhouette
    val hand = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(tip.x - u * 0.26f, tip.y + u * 0.26f)
        lineTo(tip.x - u * 0.26f, tip.y + u * 0.88f)
        lineTo(tip.x - u * 0.56f, tip.y + u * 0.74f)
        lineTo(tip.x - u * 0.66f, tip.y + u * 0.92f)
        lineTo(tip.x - u * 0.16f, tip.y + u * 1.48f)
        lineTo(tip.x + u * 0.58f, tip.y + u * 1.48f)
        lineTo(tip.x + u * 0.68f, tip.y + u * 0.88f)
        lineTo(tip.x + u * 0.26f, tip.y + u * 0.68f)
        lineTo(tip.x + u * 0.26f, tip.y + u * 0.26f)
        close()
    }
    drawPath(hand, color = ZelligeColors.Ivory)
    drawPath(
        hand,
        color = ZelligeColors.DeepBlueDark,
        style = Stroke(width = 3f * scale, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
    // Subtle fingertip highlight ring
    drawRoundRect(
        color = ZelligeColors.Ochre,
        topLeft = Offset(tip.x - u * 0.12f, tip.y + u * 0.12f),
        size = Size(u * 0.24f, u * 0.20f),
        cornerRadius = CornerRadius(u * 0.08f, u * 0.08f),
    )
}

@Composable
private fun ModeHintBanner(uiState: GameUiState) {
    val message = when (uiState.activeTutorial) {
        is TutorialHint.TapToRotate -> stringResource(R.string.tutorial_tap_to_rotate)
        is TutorialHint.DragToSwap -> stringResource(R.string.tutorial_drag_to_swap)
        null -> when {
            uiState.usedHint -> stringResource(R.string.hint_cap_notice)
            uiState.swapsEnabled -> stringResource(R.string.mode_rotate_and_swap_hint)
            else -> stringResource(R.string.mode_rotate_hint)
        }
    }
    Text(
        text = message,
        style = if (uiState.activeTutorial != null) {
            MaterialTheme.typography.titleSmall
        } else {
            MaterialTheme.typography.labelSmall
        },
        color = if (uiState.activeTutorial != null) ZelligeColors.DeepBlue else ZelligeColors.MutedInk,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ActionControlsRow(
    uiState: GameUiState,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onHint: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onUndo,
            enabled = uiState.canUndo,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
            border = BorderStroke(
                1.dp,
                if (uiState.canUndo) ZelligeColors.DeepBlue else ZelligeColors.WarmBorder,
            ),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = stringResource(R.string.action_undo),
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelLarge,
            )
        }

        OutlinedButton(
            onClick = onRestart,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
            border = BorderStroke(1.dp, ZelligeColors.DeepBlue),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = stringResource(R.string.action_restart),
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelLarge,
            )
        }

        Button(
            onClick = onHint,
            enabled = uiState.canUseHint,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ZelligeColors.Ochre,
                contentColor = ZelligeColors.Ivory,
                disabledContainerColor = ZelligeColors.SandSurface,
                disabledContentColor = ZelligeColors.MutedInk,
            ),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = stringResource(R.string.action_hint_count, uiState.hintsAvailable),
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun WinDialog(
    uiState: GameUiState,
    onReplay: () -> Unit,
    onNextDebugLevel: (() -> Unit)?,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ZelligeColors.Ivory,
            border = BorderStroke(2.dp, ZelligeColors.Ochre),
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.win_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = ZelligeColors.DeepBlue,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.win_level_subtitle, uiState.levelNumber),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZelligeColors.MutedInk,
                )
                Spacer(modifier = Modifier.height(16.dp))

                StarsRow(
                    filledStars = uiState.earnedStars,
                    starSize = 40.dp,
                )

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.moves_par, uiState.moves, uiState.parMoves),
                    style = MaterialTheme.typography.titleMedium,
                    color = ZelligeColors.Ink,
                )

                if (uiState.usedHint) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.win_hint_cap_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = ZelligeColors.Ochre,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onReplay,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ZelligeColors.DeepBlue),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = stringResource(R.string.action_replay))
                    }

                    if (onNextDebugLevel != null) {
                        Button(
                            onClick = onNextDebugLevel,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ZelligeColors.Emerald,
                                contentColor = ZelligeColors.Ivory,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.action_next_sample))
                        }
                    }
                }
            }
        }
    }
}

/** Crisp 5-point geometric star row drawn purely with Compose Canvas. */
@Composable
private fun StarsRow(
    filledStars: Int,
    starSize: Dp,
    maxStars: Int = 3,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 1..maxStars) {
            val isFilled = i <= filledStars
            Canvas(modifier = Modifier.size(starSize)) {
                val rOuter = size.minDimension * 0.46f
                val rInner = rOuter * 0.44f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val path = Path()
                for (pt in 0 until 10) {
                    val angle = -PI / 2.0 + pt * (PI / 5.0)
                    val r = if (pt % 2 == 0) rOuter else rInner
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (pt == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(
                    path = path,
                    color = if (isFilled) ZelligeColors.GoldBright else ZelligeColors.StarEmpty.copy(alpha = 0.45f),
                )
                drawPath(
                    path = path,
                    color = if (isFilled) ZelligeColors.Ochre else ZelligeColors.WarmBorder,
                    style = Stroke(width = size.minDimension * 0.055f),
                )
            }
        }
    }
}
