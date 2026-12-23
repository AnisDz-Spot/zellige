package com.zellige.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zellige.R
import com.zellige.ui.canvas.Composition3x3
import com.zellige.ui.canvas.ZelligeCompositionBoard
import com.zellige.ui.theme.ZelligeColors

/**
 * Debug-only gallery displaying all 6 solved 3x3 zellige compositions
 * with global and per-composition "Gaps" / "Seamless" toggles.
 */
@Composable
fun CompositionGalleryScreen(
    onBack: () -> Unit,
) {
    val seamlessById = remember {
        mutableStateMapOf<Composition3x3, Boolean>().apply {
            Composition3x3.entries.forEach { put(it, false) }
        }
    }
    val allSeamless = Composition3x3.entries.all { seamlessById[it] == true }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(ZelligeColors.Ivory)
            .systemBarsPadding(),
        color = ZelligeColors.Ivory,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with Back button and global Gaps/Seamless switch
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ZelligeColors.WarmBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(1.dp, ZelligeColors.DeepBlue),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ZelligeColors.DeepBlue),
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_back),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Text(
                        text = stringResource(R.string.gallery_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = ZelligeColors.DeepBlue,
                    )

                    FilterChip(
                        selected = allSeamless,
                        onClick = {
                            val next = !allSeamless
                            Composition3x3.entries.forEach { seamlessById[it] = next }
                        },
                        label = {
                            Text(
                                text = if (allSeamless) {
                                    stringResource(R.string.gallery_seamless)
                                } else {
                                    stringResource(R.string.gallery_gaps)
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ZelligeColors.Emerald,
                            selectedLabelColor = ZelligeColors.Ivory,
                            containerColor = ZelligeColors.SandSurface,
                            labelColor = ZelligeColors.DeepBlue,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = allSeamless,
                            borderColor = ZelligeColors.WarmBorder,
                            selectedBorderColor = ZelligeColors.EmeraldDark,
                        ),
                        modifier = Modifier.height(32.dp),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(Composition3x3.entries) { comp ->
                    val isSeamless = seamlessById[comp] ?: false
                    CompositionCard(
                        composition = comp,
                        index = comp.ordinal + 1,
                        seamless = isSeamless,
                        onSetSeamless = { seamlessById[comp] = it },
                    )
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun CompositionCard(
    composition: Composition3x3,
    index: Int,
    seamless: Boolean,
    onSetSeamless: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZelligeColors.WarmBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$index. ${composition.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ZelligeColors.DeepBlue,
                    )
                    Text(
                        text = "${composition.symmetryLabel} • ${composition.pieceCountLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZelligeColors.MutedInk,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToggleChip(
                        label = stringResource(R.string.gallery_gaps),
                        selected = !seamless,
                        onClick = { onSetSeamless(false) },
                    )
                    ToggleChip(
                        label = stringResource(R.string.gallery_seamless),
                        selected = seamless,
                        onClick = { onSetSeamless(true) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val side = minOf(maxWidth, 290.dp)
                ZelligeCompositionBoard(
                    composition = composition,
                    seamless = seamless,
                    boardSizeDp = side,
                )
            }
        }
    }
}

@Composable
private fun ToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false,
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
            selected = selected,
            borderColor = ZelligeColors.WarmBorder,
            selectedBorderColor = ZelligeColors.DeepBlue,
        ),
        modifier = Modifier.height(30.dp),
    )
}
