package com.tetris.game

import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.test.core.app.ApplicationProvider
import com.tetris.game.core.game.Piece
import com.tetris.game.core.game.PieceType
import com.tetris.game.ui.viewmodel.TetrisViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Job
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * VALIDACIÓN AUTOMATIZADA DEL MODAL DE CELEBRACIÓN (nivel ViewModel):
 *
 * Simula exactamente lo que hace el jugador que golpea la pantalla para
 * saltarse la animación: miles de pulsaciones rápidas (tap + todas las
 * acciones de juego + pausa) durante la celebración, durante la transición
 * de cierre y antes de cualquier skip.
 *
 * Resultado exigido (1000 pulsaciones ≡ 1 pulsación):
 * - 0 excepciones
 * - 0 cambios de estado duplicados (el tablero y la puntuación no mutan
 *   durante la celebración: el motor y el ViewModel bloquean toda entrada)
 * - el cambio de nivel se ejecuta UNA sola vez
 * - la gravedad se inicia UNA sola vez (la pieza cae exactamente 1 fila por
 *   cadencia tras el skip)
 * - skipCelebration es idempotente: 1000 skips = 1 skip
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CelebrationInputStressTest {

    private lateinit var vm: TetrisViewModel

    @Before
    fun setup() {
        vm = TetrisViewModel(ApplicationProvider.getApplicationContext())
        // Partida "empezada" sin audio (evita DataStore/SoundPool en el test).
        setVmFlow("_hasStarted", true)
        setEngine("level", 1)
    }

    @After
    fun teardown() {
        runCatching { invokeVm("onCleared") }
    }

    // ------------------------------------------------------------- reflexión

    private fun engine(): Any {
        val f = TetrisViewModel::class.java.getDeclaredField("engine").apply { isAccessible = true }
        return f.get(vm)
    }

    private fun setEngine(field: String, value: Any) {
        val f = engine().javaClass.getDeclaredField(field).apply { isAccessible = true }
        f.set(engine(), value)
        val p = engine().javaClass.getDeclaredMethod("publish").apply { isAccessible = true }
        p.invoke(engine())
    }

    private fun setVmFlow(field: String, value: Boolean) {
        val f = TetrisViewModel::class.java.getDeclaredField(field).apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (f.get(vm) as MutableStateFlow<Boolean>).value = value
    }

    private fun invokeVm(method: String): Any? {
        val m = TetrisViewModel::class.java.getDeclaredMethod(method).apply { isAccessible = true }
        return m.invoke(vm)
    }

    private fun gravityJobActive(): Boolean {
        val f = TetrisViewModel::class.java.getDeclaredField("gravityJob").apply { isAccessible = true }
        return (f.get(vm) as? Job)?.isActive == true
    }

    private fun advanceMain(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun startCelebration() {
        setEngine("level", 2)
        invokeVm("afterEngineChange")
        assertTrue("Debe estar celebrando", vm.gameState.value.isCelebrating)
    }

    /** Todas las entradas de usuario que puede emitir la UI en un solo toque. */
    private fun burstOfInputs() {
        vm.moveLeft(); vm.moveRight(); vm.rotateCW(); vm.rotateCCW()
        vm.softDrop(); vm.hardDrop(); vm.hold(); vm.togglePause()
    }

    // ----------------------------------------------------------------- tests

    @Test
    fun milPulsacionesSinSkipDuranteCelebracion_estadoIntacto() {
        startCelebration()
        val snapshot = vm.gameState.value

        repeat(1000) { burstOfInputs() }

        // 0 excepciones (el test lanzaría) y el estado NO mutó:
        assertTrue("Sigue celebrando (ninguna entrada la interrumpió)", vm.gameState.value.isCelebrating)
        assertEquals("El tablero no cambió", snapshot.board, vm.gameState.value.board)
        assertEquals("La pieza actual no cambió", snapshot.currentPiece, vm.gameState.value.currentPiece)
        assertEquals("La puntuación no cambió", snapshot.score, vm.gameState.value.score)
        assertEquals("Las líneas no cambiaron", snapshot.lines, vm.gameState.value.lines)
        assertEquals("El nivel no cambió", snapshot.level, vm.gameState.value.level)
        assertFalse("La pausa no se activó", vm.gameState.value.isPaused)
    }

    @Test
    fun milPulsacionesConSkip_equivalenteAUnaSola() {
        startCelebration()
        val snapshot = vm.gameState.value

        repeat(1000) {
            vm.skipCelebration() // la 1ª cierra; las 999 restantes son no-op
            burstOfInputs()      // tras el cierre caen en el juego reanudado (normal)
        }

        assertFalse("Celebración cerrada tras la 1ª pulsación", vm.gameState.value.isCelebrating)
        assertEquals("El nivel se conserva (sin doble cambio)", 2, vm.gameState.value.level)
        assertEquals("Las líneas no cambiaron", snapshot.lines, vm.gameState.value.lines)
        assertFalse("La pausa no se activó", vm.gameState.value.isPaused)
        assertTrue("La gravedad quedó reanudada (una sola)", gravityJobActive())
    }

    @Test
    fun milSkipsDuranteTransicion_unoSoloEfectivo() {
        startCelebration()

        // Pulsaciones continuas durante la desaparición de la bailarina y el
        // comienzo del siguiente nivel: solo el primer skip tiene efecto.
        vm.skipCelebration()
        repeat(999) {
            vm.skipCelebration()
            vm.hardDrop()
            vm.moveLeft()
            vm.rotateCW()
        }

        assertFalse(vm.gameState.value.isCelebrating)
        assertEquals(2, vm.gameState.value.level)
        assertFalse(vm.gameState.value.isPaused)
        assertTrue(gravityJobActive())
    }

    @Test
    fun skipSinCelebracionActiva_esNoOp() {
        assertFalse(vm.gameState.value.isCelebrating)
        repeat(100) { vm.skipCelebration() } // no-op, no lanza, no toca el estado
        assertFalse(vm.gameState.value.isCelebrating)
        assertEquals(1, vm.gameState.value.level)
    }

    @Test
    fun gravedadUnica_trasSkip_laPiezaCaeUnaFilaPorCadencia() {
        startCelebration()
        // Pieza real en el aire (tablero vacío): posición y de aterrizaje conocida.
        val piece = Piece(type = PieceType.I, x = 3, y = 0)
        setEngine("currentPiece", piece)

        // Durante la celebración la gravedad está detenida: la pieza NO cae
        // aunque pase tiempo real (el job de gravedad no está activo).
        advanceMain(3_000)

        // Skip: publica el estado (con la pieza) y reanuda la gravedad UNA vez.
        vm.skipCelebration()
        assertFalse(vm.gameState.value.isCelebrating)
        val yTrasSkip = vm.gameState.value.currentPiece!!.y
        assertEquals("La pieza no cayó durante la celebración", 0, yTrasSkip)

        val cadence = engine().javaClass.getMethod("getGravity").invoke(engine()) as Long
        assertTrue("Cadencia de nivel 2 positiva: $cadence", cadence > 0)

        // 2 cadencias → exactamente 2 filas (una sola gravedad: si hubiera dos
        // jobs, la pieza caería el doble en el mismo tiempo).
        advanceMain(cadence)
        assertEquals(1, vm.gameState.value.currentPiece!!.y)
        advanceMain(cadence)
        assertEquals(2, vm.gameState.value.currentPiece!!.y)
    }

    @Test
    fun onClearedDurantePulsacionesMasivas_noLanza() {
        startCelebration()
        val m = ViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }
        m.invoke(vm)

        // Pulsaciones tras limpiar el ViewModel: no deben lanzar nada.
        repeat(500) { burstOfInputs() }
        repeat(500) { vm.skipCelebration() }
        advanceMain(5_200)
        assertTrue("Sin excepción tras onCleared + pulsaciones", true)
    }
}
