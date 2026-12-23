package com.zellige.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zellige.BuildConfig
import com.zellige.R
import com.zellige.core.model.Board
import com.zellige.ui.canvas.ZelligeTile
import com.zellige.ui.theme.ZelligeColors
import com.zellige.ui.vm.GameUiState
import com.zellige.ui.vm.GameViewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameScreen(
    uiState: GameUiState,
    onTileTapped: (Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onHint: () -> Unit,
    onToggleSwapMode: () -> Unit,
    onSelectDebugLevel: (Int) -> Unit,
) {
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

                // Allocate ~30% of available height to target, ~64% to main board,
                // capped by available width so square grids always stay cleanly inside bounds.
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
                            boardSizeDp = targetSide,
                        )
                    }

                    key(uiState.boardGeneration) {
                        PlayableBoard(
                            board = uiState.session.board,
                            visualRotationSteps = uiState.visualRotationSteps,
                            lockedIndices = uiState.session.lockedIndices,
                            selectedSwapIndex = uiState.selectedSwapIndex,
                            boardSizeDp = boardSide,
                            onTileTapped = onTileTapped,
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
                onToggleSwapMode = onToggleSwapMode,
            )
        }
    }

    if (uiState.isSolved) {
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
            modifier = Modifier.padding(end = 6.dp),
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
                    .padding(horizontal = 3.dp)
                    .height(30.dp),
            )
        }
    }
}

@Composable
private fun TargetBoardPreview(
    board: Board,
    boardSizeDp: Dp,
) {
    val gap = when (board.size) {
        3 -> 3.dp
        4 -> 2.5.dp
        else -> 2.dp
    }
    Box(
        modifier = Modifier
            .size(boardSizeDp)
            .clip(RoundedCornerShape(12.dp))
            .background(ZelligeColors.Grout)
            .border(1.5.dp, ZelligeColors.DeepBlue.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(gap + 2.dp),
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
    board: Board,
    visualRotationSteps: List<Int>,
    lockedIndices: Set<Int>,
    selectedSwapIndex: Int?,
    boardSizeDp: Dp,
    onTileTapped: (Int) -> Unit,
) {
    val gap = when (board.size) {
        3 -> 6.dp
        4 -> 5.dp
        else -> 3.5.dp
    }
    Box(
        modifier = Modifier
            .size(boardSizeDp)
            .clip(RoundedCornerShape(16.dp))
            .background(ZelligeColors.Grout)
            .border(2.dp, ZelligeColors.WarmBorder, RoundedCornerShape(16.dp))
            .padding(gap + 3.dp),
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
                        val index = board.indexOf(row, col)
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
                        val interactionSource = remember(index) { MutableInteractionSource() }
                        ZelligeTile(
                            kind = tile.kind,
                            rotationDegrees = animatedAngle,
                            isLocked = index in lockedIndices,
                            isSelected = index == selectedSwapIndex,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                ) { onTileTapped(index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeHintBanner(uiState: GameUiState) {
    val message = when {
        uiState.isSwapMode && uiState.selectedSwapIndex != null ->
            stringResource(R.string.mode_swap_second)
        uiState.isSwapMode ->
            stringResource(R.string.mode_swap_first)
        uiState.usedHint ->
            stringResource(R.string.hint_cap_notice)
        else ->
            stringResource(R.string.mode_rotate_hint)
    }
    Text(
        text = message,
        style = MaterialTheme.typography.labelSmall,
        color = if (uiState.isSwapMode) ZelligeColors.EmeraldDark else ZelligeColors.MutedInk,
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
    onToggleSwapMode: () -> Unit,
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
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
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
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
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

        if (uiState.swapsEnabled) {
            Button(
                onClick = onToggleSwapMode,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isSwapMode) {
                        ZelligeColors.Emerald
                    } else {
                        ZelligeColors.SandSurface
                    },
                    contentColor = if (uiState.isSwapMode) {
                        ZelligeColors.Ivory
                    } else {
                        ZelligeColors.DeepBlue
                    },
                ),
                border = BorderStroke(
                    1.dp,
                    if (uiState.isSwapMode) ZelligeColors.EmeraldDark else ZelligeColors.WarmBorder,
                ),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.action_swap),
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Button(
            onClick = onHint,
            enabled = uiState.canUseHint,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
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
