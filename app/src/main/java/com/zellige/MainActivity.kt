package com.zellige

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zellige.ui.screens.CompositionGalleryScreen
import com.zellige.ui.screens.GameScreen
import com.zellige.ui.theme.ZelligeTheme
import com.zellige.ui.vm.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZelligeTheme {
                var showGallery by rememberSaveable { mutableStateOf(false) }

                if (BuildConfig.DEBUG && showGallery) {
                    CompositionGalleryScreen(onBack = { showGallery = false })
                } else {
                    val gameViewModel: GameViewModel = viewModel()
                    val uiState by gameViewModel.uiState.collectAsState()
                    GameScreen(
                        uiState = uiState,
                        onTileTapped = gameViewModel::onTileTapped,
                        onSwapTiles = gameViewModel::onSwapTiles,
                        onUndo = gameViewModel::undo,
                        onRestart = gameViewModel::restart,
                        onHint = gameViewModel::useHint,
                        onSelectDebugLevel = gameViewModel::loadLevel,
                        onOpenGallery = { showGallery = true },
                    )
                }
            }
        }
    }
}
