package com.tetris.game

import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.test.core.app.ApplicationProvider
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
 * VALIDACIÓN AUTOMATIZADA DE LA CELEBRACIÓN (nivel ViewModel):
 *
 * Ejecuta la máquina de estados REAL de la celebración (TetrisViewModel +
 * GameEngine) cientos de veces con el reloj virtual de Robolectric:
 * - 100+ celebraciones consecutivas de subida de nivel (niveles 2..20)
 * - cambios rápidos de nivel (reentrada durante celebración)
 * - cambios lentos (celebración completada y gravedad reanudada)
 * - reinicio (startGame) durante la celebración
 * - pausa durante la celebración (debe ignorarse)
 * - game over simultáneo a la subida de nivel (no debe celebrar)
 * - onCleared (salida de la pantalla) durante la celebración
 *
 * Resultado exigido: 0 excepciones, celebración siempre termina, el nivel se
 * conserva y la gravedad se reanuda.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CelebrationViewModelStressTest {

    private lateinit var vm: TetrisViewModel

    @Before
    fun setup() {
        vm = TetrisViewModel(ApplicationProvider.getApplicationContext())
        // La partida está "empezada" sin audio (evita DataStore/SoundPool en el test).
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
        // Reconstruir el GameState publicado: el motor lee los campos vivos en
        // publish(); getGameState() devuelve el flujo (como en el flujo real,
        // donde publish() ocurre en lockPiece/tick).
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

    // ----------------------------------------------------------------- tests

    @Test
    fun cienCelebracionesConsecutivasSinExcepciones() {
        var currentLevel = 1
        repeat(100) { i ->
            // Partidas reales: el nivel solo sube (2→20). Al llegar a 20 se
            // simula una partida nueva (reset de prev* + motor), como startGame.
            currentLevel = if (currentLevel >= 20) {
                resetForNewGame()
                2
            } else {
                currentLevel + 1
            }
            val targetLevel = currentLevel
            setEngine("level", targetLevel)
            invokeVm("afterEngineChange")

            assertTrue("Iteración $i: debe estar celebrando (nivel $targetLevel)", vm.gameState.value.isCelebrating)

            // Mitad de la celebración (frames de animación)
            advanceMain(2_000)
            assertTrue("Iteración $i: sigue celebrando a mitad", vm.gameState.value.isCelebrating)

            // Fin de los 5 s
            advanceMain(3_200)
            assertFalse("Iteración $i: la celebración debe terminar sola", vm.gameState.value.isCelebrating)
            assertEquals("Iteración $i: el nivel debe conservarse", targetLevel, vm.gameState.value.level)

            // La gravedad debe haberse reanudado (job activo)
            assertTrue("Iteración $i: la gravedad debe reanudarse tras celebrar", gravityJobActive())

            // Limpiar para la siguiente iteración (parar gravedad: el estado de
            // nivel ya quedó sincronizado por afterEngineChange).
            invokeVm("stopGravity")
        }
    }

    /** Simula startGame(): resetea los marcadores del ViewModel y el motor. */
    private fun resetForNewGame() {
        setVm("prevLevel", 1)
        setVm("prevLines", 0)
        setVm("prevGarbageRows", 0)
        setEngine("level", 1)
        setEngine("lines", 0)
    }

    private fun setVm(field: String, value: Any) {
        val f = TetrisViewModel::class.java.getDeclaredField(field).apply { isAccessible = true }
        f.set(vm, value)
    }

    @Test
    fun cambioRapidoDeNivelDuranteCelebracionNoReentra() {
        setEngine("level", 2)
        invokeVm("afterEngineChange")
        advanceMain(1_000)
        assertTrue(vm.gameState.value.isCelebrating)

        // Segundo level-up DURANTE la celebración: debe ignorarse (guard).
        setEngine("level", 3)
        invokeVm("afterEngineChange")
        assertTrue("Sigue celebrando la primera (sin reentrada)", vm.gameState.value.isCelebrating)

        advanceMain(4_300)
        assertFalse(vm.gameState.value.isCelebrating)
        assertEquals(3, vm.gameState.value.level)
        invokeVm("stopGravity")
    }

    @Test
    fun celebracionLentaCompletaYReanuda() {
        setEngine("level", 2)
        invokeVm("afterEngineChange")
        assertTrue(vm.gameState.value.isCelebrating)

        advanceMain(5_100)
        assertFalse(vm.gameState.value.isCelebrating)
        assertTrue(gravityJobActive())
        invokeVm("stopGravity")
    }

    @Test
    fun reinicioDuranteCelebracionCancelaLimpio() {
        setEngine("level", 2)
        invokeVm("afterEngineChange")
        advanceMain(1_000)
        assertTrue(vm.gameState.value.isCelebrating)

        // startGame cancela el job de celebración (debe relanzar CancellationException,
        // NO recuperar) y resetea el motor.
        vm.startGame()
        assertFalse("startGame debe limpiar el flag de celebración", vm.gameState.value.isCelebrating)
        assertEquals(1, vm.gameState.value.level)

        // Esperar más de 5 s: no debe aparecer una celebración fantasma ni relanzar
        // efectos sobre el estado ya reseteado.
        advanceMain(5_200)
        assertFalse(vm.gameState.value.isCelebrating)
        assertEquals(1, vm.gameState.value.level)
    }

    @Test
    fun pausaDuranteCelebracionSeIgnora() {
        setEngine("level", 2)
        invokeVm("afterEngineChange")
        advanceMain(500)

        vm.togglePause() // el motor bloquea pausa durante celebración
        assertTrue("La pausa no debe interrumpir la celebración", vm.gameState.value.isCelebrating)

        advanceMain(4_800)
        assertFalse(vm.gameState.value.isCelebrating)
        assertTrue(gravityJobActive())
        invokeVm("stopGravity")
    }

    @Test
    fun gameOverSimultaneoASubidaDeNivelNoCelebra() {
        setEngine("level", 3)
        setEngine("isGameOver", true)
        invokeVm("afterEngineChange")

        assertFalse("Game over simultáneo: no debe celebrar", vm.gameState.value.isCelebrating)
        advanceMain(5_200)
        assertFalse(vm.gameState.value.isCelebrating)
    }

    @Test
    fun nivel20NoCelebraSiPartidaTerminada() {
        setEngine("level", 20)
        setEngine("isFinished", true)
        invokeVm("afterEngineChange")

        assertFalse("Victoria (isFinished): no debe celebrar", vm.gameState.value.isCelebrating)
        advanceMain(5_200)
        assertFalse(vm.gameState.value.isCelebrating)
    }

    @Test
    fun onClearedDuranteCelebracionNoLanza() {
        setEngine("level", 2)
        invokeVm("afterEngineChange")
        advanceMain(1_000)
        assertTrue(vm.gameState.value.isCelebrating)

        // Salida de la pantalla: el ViewModel se limpia a mitad de celebración.
        val m = ViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }
        m.invoke(vm)

        // El scope está cancelado: avanzar el reloj no debe lanzar nada.
        advanceMain(5_200)
        assertTrue("Sin excepción tras onCleared durante celebración", true)
    }

    @Test
    fun subidaDeDosNivelesEnUnSoloBloqueoCelebraUnaVez() {
        // El motor puede subir 1→3 en un solo clear; solo debe haber UNA celebración.
        setEngine("level", 3)
        invokeVm("afterEngineChange")

        assertTrue(vm.gameState.value.isCelebrating)
        assertEquals("La celebración muestra el nivel nuevo", 3, vm.gameState.value.level)
        advanceMain(5_200)
        assertFalse(vm.gameState.value.isCelebrating)
        invokeVm("stopGravity")
    }
}
