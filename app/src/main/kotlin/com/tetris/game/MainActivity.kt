package com.tetris.game

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tetris.game.ui.screens.GameScreen
import com.tetris.game.ui.screens.MainMenuScreen
import com.tetris.game.ui.screens.RecordsScreen
import com.tetris.game.ui.screens.SettingsScreen
import com.tetris.game.ui.theme.TetrisTheme
import com.tetris.game.ui.viewmodel.TetrisViewModel

/** Destinos de navegación simples (estado local, sin librería de navegación). */
enum class Screen {
    MAIN_MENU, GAME, SETTINGS, RECORDS
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // El juego es 100% vertical: refuerzo programático además del manifest.
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        setContent {
            TetrisTheme {
                var screen by remember { mutableStateOf(Screen.MAIN_MENU) }
                val tetrisViewModel: TetrisViewModel = viewModel()

                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        (fadeIn(animationSpec = androidx.compose.animation.core.tween(220)) +
                            scaleIn(initialScale = 0.96f)) togetherWith
                            (fadeOut(animationSpec = androidx.compose.animation.core.tween(180)) +
                                scaleOut(targetScale = 1.04f))
                    },
                    label = "screenTransition"
                ) { target ->
                    when (target) {
                        Screen.MAIN_MENU -> MainMenuScreen(
                            viewModel = tetrisViewModel,
                            modifier = Modifier,
                            onPlay = {
                                tetrisViewModel.playButtonSound()
                                screen = Screen.GAME
                            },
                            onSettings = {
                                tetrisViewModel.playButtonSound()
                                screen = Screen.SETTINGS
                            },
                            onRecords = {
                                tetrisViewModel.playButtonSound()
                                screen = Screen.RECORDS
                            }
                        )
                        Screen.GAME -> {
                            // RC8: Android Back → mismo flujo que la flecha UI.
                            BackHandler(onBack = { tetrisViewModel.requestBackAndPause() })
                            GameScreen(
                                viewModel = tetrisViewModel,
                                modifier = Modifier,
                                onExit = {
                                    tetrisViewModel.playButtonSound()
                                    tetrisViewModel.abandonGame()
                                    screen = Screen.MAIN_MENU
                                },
                                onShowRecords = {
                                    tetrisViewModel.playButtonSound()
                                    screen = Screen.RECORDS
                                }
                            )
                        }
                        Screen.SETTINGS -> SettingsScreen(
                            viewModel = tetrisViewModel,
                            modifier = Modifier,
                            onBack = {
                                tetrisViewModel.playButtonSound()
                                screen = Screen.MAIN_MENU
                            }
                        )
                        Screen.RECORDS -> RecordsScreen(
                            viewModel = tetrisViewModel,
                            modifier = Modifier,
                            onBack = {
                                tetrisViewModel.playButtonSound()
                                screen = Screen.MAIN_MENU
                            }
                        )
                    }
                }
            }
        }
    }
}
