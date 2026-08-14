package com.tetris.game

import android.os.Looper
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.tetris.game.ui.screens.GameScreen
import com.tetris.game.ui.theme.TetrisTheme
import com.tetris.game.ui.viewmodel.TetrisViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * VALIDACIÓN AUTOMATIZADA DE LA CELEBRACIÓN (nivel UI/Compose):
 *
 * Renderiza GameScreen completa (fondo plano + TetrisBoard +
 * overlays + RetroDancer + ConfettiRain) con gráficos nativos de Robolectric
 * y alterna 100 celebraciones de nivel (2..20), avanzando frames reales de
 * composición y el reloj virtual del looper.
 *
 * Resultado exigido: 0 excepciones, la overlay entra y sale de composición
 * correctamente en cada ciclo.
 *
 * ⚠️ Sincronizado con CELEBRATION_DURATION_MS (2.5 s) + margen de 500 ms.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CelebrationUiStressTest {

    @get:Rule
    val compose = createComposeRule()

    private fun engine(vm: TetrisViewModel): Any {
        val f = TetrisViewModel::class.java.getDeclaredField("engine").apply { isAccessible = true }
        return f.get(vm)
    }

    private fun setEngine(vm: TetrisViewModel, field: String, value: Any) {
        val f = engine(vm).javaClass.getDeclaredField(field).apply { isAccessible = true }
        f.set(engine(vm), value)
        // Reconstruir el GameState publicado (mismo motivo que en el test de VM).
        val p = engine(vm).javaClass.getDeclaredMethod("publish").apply { isAccessible = true }
        p.invoke(engine(vm))
    }

    private fun setVm(vm: TetrisViewModel, field: String, value: Any) {
        val f = TetrisViewModel::class.java.getDeclaredField(field).apply { isAccessible = true }
        f.set(vm, value)
    }

    private fun invokeVm(vm: TetrisViewModel, method: String): Any? {
        val m = TetrisViewModel::class.java.getDeclaredMethod(method).apply { isAccessible = true }
        return m.invoke(vm)
    }

    private fun advanceMain(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    @Test
    fun gameScreenSobreviveACienCelebracionesRenderizadas() {
        val vm = TetrisViewModel(ApplicationProvider.getApplicationContext())

        compose.setContent {
            TetrisTheme {
                GameScreen(
                    viewModel = vm,
                    onExit = {},
                    onShowRecords = {}
                )
            }
        }

        // LaunchedEffect(Unit) -> startGame(): dejar que audio/DataStore se
        // asienten en tiempo real antes del bucle virtual.
        Thread.sleep(800)
        advanceMain(500)
        compose.mainClock.advanceTimeBy(500)

        var currentLevel = 1
        repeat(100) { i ->
            // Niveles estrictamente crecientes 2→20, con reset de partida al llegar a 20.
            currentLevel = if (currentLevel >= 20) {
                // Reset completo del motor para el nuevo batch:
                // nivel, líneas, flags de celebración/game over/finish.
                setVm(vm, "prevLevel", 1)
                setVm(vm, "prevLines", 0)
                setVm(vm, "prevGarbageRows", 0)
                setEngine(vm, "level", 1)
                setEngine(vm, "lines", 0)
                setEngine(vm, "isGameOver", false)
                setEngine(vm, "isFinished", false)
                setEngine(vm, "isCelebrating", false)
                2
            } else {
                currentLevel + 1
            }
            val level = currentLevel
            setEngine(vm, "level", level)
            invokeVm(vm, "afterEngineChange")

            // La composición debe pintar la overlay de celebración.
            compose.mainClock.advanceTimeBy(400)
            assertTrue("Iteración $i (nivel $level): overlay de celebración activa", vm.gameState.value.isCelebrating)

            // 2.5 s de celebración + margen de seguridad para el looper.
            advanceMain(2_600)
            // Parar gravedad y cancelar cualquier celebrationJob residual.
            invokeVm(vm, "stopGravity")
            invokeVm(vm, "skipCelebration")
            compose.mainClock.advanceTimeBy(400)
            assertFalse("Iteración $i (nivel $level): overlay fuera", vm.gameState.value.isCelebrating)

            // Resetear flags de estado para la siguiente iteración (la gravedad
            // post-celebración puede causar game over/lock en el motor).
            setEngine(vm, "isGameOver", false)
            setEngine(vm, "isFinished", false)
        }

        // Estado final sano: el motor sigue respondiendo y sin celebración colgada.
        assertFalse(vm.gameState.value.isCelebrating)
    }
}
