package com.tetris.game

import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.tetris.game.ui.screens.GameScreen
import com.tetris.game.ui.theme.TetrisTheme
import com.tetris.game.ui.viewmodel.TetrisViewModel
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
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
 * VALIDACIÓN AUTOMATIZADA DEL MODAL DE CELEBRACIÓN (nivel UI/Compose):
 *
 * Renderiza GameScreen REAL y dispara eventos táctiles físicos contra la
 * pantalla de celebración:
 * - 1000 pulsaciones rápidas consecutivas (tap acelerado)
 * - multitouch con 4 dedos simultáneos (down/move/up en paralelo)
 * - mantener pulsado (down sin up durante 500 ms)
 * - pulsaciones mientras la bailarina desaparece (transición de cierre)
 * - pulsaciones mientras comienza el siguiente nivel
 *
 * Resultado exigido: 0 excepciones, 0 ANR, el primer toque cierra la
 * celebración UNA vez, el nivel no se duplica y la gravedad queda activa.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CelebrationUiInputTest {

    @get:Rule
    val compose = createComposeRule()

    private fun engine(vm: TetrisViewModel): Any {
        val f = TetrisViewModel::class.java.getDeclaredField("engine").apply { isAccessible = true }
        return f.get(vm)
    }

    private fun setEngine(vm: TetrisViewModel, field: String, value: Any) {
        val f = engine(vm).javaClass.getDeclaredField(field).apply { isAccessible = true }
        f.set(engine(vm), value)
        val p = engine(vm).javaClass.getDeclaredMethod("publish").apply { isAccessible = true }
        p.invoke(engine(vm))
    }

    private fun invokeVm(vm: TetrisViewModel, method: String): Any? {
        val m = TetrisViewModel::class.java.getDeclaredMethod(method).apply { isAccessible = true }
        return m.invoke(vm)
    }

    private fun gravityJobActive(vm: TetrisViewModel): Boolean {
        val f = TetrisViewModel::class.java.getDeclaredField("gravityJob").apply { isAccessible = true }
        return (f.get(vm) as? Job)?.isActive == true
    }

    private fun advanceMain(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun newGameVm(): TetrisViewModel {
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
        // asienten en tiempo real antes del reloj virtual.
        Thread.sleep(800)
        advanceMain(500)
        compose.mainClock.advanceTimeBy(500)
        return vm
    }

    private fun forceCelebration(vm: TetrisViewModel) {
        setEngine(vm, "level", 2)
        invokeVm(vm, "afterEngineChange")
        compose.mainClock.advanceTimeBy(400)
        assertTrue("Overlay de celebración activo", vm.gameState.value.isCelebrating)
    }

    // ----------------------------------------------------------------- tests

    @Test
    fun milTapsRapidosDuranteCelebracion_ceroExcepciones() {
        val vm = newGameVm()
        forceCelebration(vm)

        // 1000 pulsaciones rápidas repartidas por TODA la pantalla (el overlay
        // es fillMaxSize): el primer down consume y cierra; el resto se
        // consume mientras el overlay existe y luego cae en el juego reanudado.
        val w = 800
        val h = 1200
        compose.onRoot().performTouchInput {
            repeat(1000) { i ->
                down(Offset((i % 13) * 61f, (i % 19) * 63f))
                up()
            }
        }
        compose.mainClock.advanceTimeBy(400)

        assertFalse("Celebración cerrada por el primer toque", vm.gameState.value.isCelebrating)
        assertEquals("El nivel no se duplicó", 2, vm.gameState.value.level)
        assertTrue("Gravedad reanudada (una sola)", gravityJobActive(vm))
        // El test termina sin excepción: 0 crashes en composición/input.
        assertTrue(true)
    }

    @Test
    fun multitouchCuatroDedosDuranteCelebracion_ceroExcepciones() {
        val vm = newGameVm()
        forceCelebration(vm)

        // 50 ráfagas de 4 dedos simultáneos (down/move/up en paralelo) sobre
        // la pantalla de celebración.
        repeat(50) { r ->
            compose.onRoot().performTouchInput {
                down(0, Offset(80f, 300f + r))
                down(1, Offset(320f, 300f + r))
                down(2, Offset(80f, 700f))
                down(3, Offset(320f, 700f))
                moveTo(0, Offset(140f, 380f))
                moveTo(1, Offset(380f, 380f))
                moveTo(2, Offset(140f, 780f))
                moveTo(3, Offset(380f, 780f))
                up(0)
                up(1)
                up(2)
                up(3)
            }
        }
        compose.mainClock.advanceTimeBy(400)

        assertFalse("Celebración cerrada (primer down del multitouch)", vm.gameState.value.isCelebrating)
        assertEquals(2, vm.gameState.value.level)
        assertTrue(gravityJobActive(vm))
    }

    @Test
    fun mantenerPulsadoYArrastreDuranteCelebracion_ceroExcepciones() {
        val vm = newGameVm()
        forceCelebration(vm)

        // Mantener pulsado 500 ms sobre el centro de la pantalla.
        compose.onRoot().performTouchInput {
            down(Offset(200f, 600f))
            advanceEventTime(500)
            up()
        }
        // Arrastre largo por toda la pantalla.
        compose.onRoot().performTouchInput {
            down(Offset(30f, 200f))
            repeat(30) { i -> moveTo(Offset(30f + i * 25f, 200f + i * 20f)) }
            up()
        }
        compose.mainClock.advanceTimeBy(400)

        assertFalse(vm.gameState.value.isCelebrating)
        assertEquals(2, vm.gameState.value.level)
        assertTrue(gravityJobActive(vm))
    }

    @Test
    fun pulsacionesDuranteTransicionYReanudacion_ceroExcepciones() {
        val vm = newGameVm()
        forceCelebration(vm)

        // Pulsaciones continuas mientras la bailarina desaparece y el
        // siguiente nivel comienza: ninguna debe duplicar el cambio de nivel
        // ni crear celebraciones fantasma.
        repeat(300) { i ->
            compose.onRoot().performTouchInput {
                down(Offset(60f + (i % 10) * 40f, 100f + (i % 8) * 60f))
                up()
            }
        }
        // Esperar más de la duración completa de la celebración original:
        // no debe reaparecer ni ejecutarse un segundo cambio de nivel.
        advanceMain(5_500)
        compose.mainClock.advanceTimeBy(400)

        assertFalse("Sin celebración fantasma tras la transición", vm.gameState.value.isCelebrating)
        assertEquals("Nivel único", 2, vm.gameState.value.level)
        assertTrue(gravityJobActive(vm))
    }
}
