package com.tetris.game

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.tetris.game.ui.screens.GameScreen
import com.tetris.game.ui.theme.TetrisTheme
import com.tetris.game.ui.viewmodel.TetrisViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * VALIDACIÓN DEL MARCO UNIFORME (BUG 2) en varias resoluciones y
 * relaciones de aspecto:
 *
 * - Las barras del sistema (status/navigation) se pintan del color del marco
 *   (surface del tema) → sin bandas negras/grises en ningún borde.
 * - La zona inferior (controles) es una pieza única de marco que llega hasta
 *   el borde inferior de la pantalla → sin franja de escenario/líneas bajo
 *   los botones.
 *
 * Se renderiza GameScreen real en 3 configuraciones (móvil pequeño, móvil
 * estándar, tablet) y se verifica estructura y colores de ventana.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FrameUniformityTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun renderGame() {
        val vm = TetrisViewModel(ApplicationProvider.getApplicationContext())
        compose.setContent {
            // Tema oscuro forzado: el juego es arcade nocturno por diseño.
            TetrisTheme(darkTheme = true) {
                GameScreen(
                    viewModel = vm,
                    onExit = {},
                    onShowRecords = {}
                )
            }
        }
        Thread.sleep(800)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        compose.mainClock.advanceTimeBy(500)
    }

    private fun assertSystemBarsMatchFrame() {
        val expected = Color(0xFF161B2E).toArgb() // DarkColors.surface
        val window = compose.activity.window
        assertEquals("statusBarColor = color del marco", expected, window.statusBarColor)
        assertEquals("navigationBarColor = color del marco", expected, window.navigationBarColor)
    }

    private fun assertControlsTouchBottomEdge() {
        val rootH = compose.onRoot().fetchSemanticsNode().size.height
        // El nodo con la descripción es el ICONO, centrado dentro del botón:
        // (altura fila de controles 74dp − icono 27dp) / 2 = 23,5dp desde el
        // borde inferior del botón. El borde del botón = borde del marco.
        val controlsBottom = compose.onNodeWithContentDescription("Bajar")
            .fetchSemanticsNode().boundsInRoot.bottom
        val iconCenterOffset = with(compose.density) { (74.dp - 27.dp) / 2 }.value
        val frameBottom = controlsBottom + iconCenterOffset
        assertEquals(
            "El marco inferior (fila de controles) llega al borde inferior de la " +
                "pantalla (frameBottom=$frameBottom px, root=$rootH px)",
            rootH.toFloat(), frameBottom,
            2f
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp") // móvil pequeño
    fun marcoUniformeMovilPequeno() {
        renderGame()
        assertSystemBarsMatchFrame()
        assertControlsTouchBottomEdge()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp") // móvil estándar (p.ej. Pixel)
    fun marcoUniformeMovilEstandar() {
        renderGame()
        assertSystemBarsMatchFrame()
        assertControlsTouchBottomEdge()
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp") // tablet
    fun marcoUniformeTablet() {
        renderGame()
        assertSystemBarsMatchFrame()
        assertControlsTouchBottomEdge()
    }
}
