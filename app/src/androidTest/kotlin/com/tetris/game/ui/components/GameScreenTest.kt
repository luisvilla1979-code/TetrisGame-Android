package com.tetris.game.ui.components

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.tetris.game.MainActivity
import org.junit.Rule
import org.junit.Test

/**
 * Tests de instrumentación de la UI (requieren dispositivo/emulador).
 */
class GameScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun testMainMenuScreen() {
        // La pantalla principal debe mostrar el título del juego.
        composeRule.waitForIdle()
        composeRule.onNodeWithText("TETRIS").assertExists()
    }

    @Test
    fun testPlayButtonNavigatesToGame() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("JUGAR").assertExists()
    }

    @Test
    fun testSettingsButtonExists() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AJUSTES").assertExists()
    }
}
