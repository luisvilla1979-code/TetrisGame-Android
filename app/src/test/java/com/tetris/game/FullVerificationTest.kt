package com.tetris.game

import com.tetris.game.core.game.Board
import com.tetris.game.core.game.CellType
import com.tetris.game.core.game.GameEngine
import com.tetris.game.core.game.LevelSystem
import com.tetris.game.core.game.StarterBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verificación completa de los 20 niveles: sin crashes, progresión, final. */
class FullVerificationTest {

    @Test
    fun `la progresion de velocidad es monotona decreciente hasta nivel 25`() {
        var prev = Long.MAX_VALUE
        for (level in 1..25) {
            val g = LevelSystem.gravityForLevel(level)
            assertTrue("nivel $level: $g >= $prev", g <= prev)
            assertTrue("nivel $level: $g < 58", g >= LevelSystem.MIN_SPEED_MS)
            prev = g
        }
    }

    @Test
    fun `el motor no lanza excepciones simulando partida hasta nivel 25`() {
        val engine = GameEngine()
        engine.startGame()
        var lastLevel = 1
        var ticks = 0
        val maxTicks = 200_000 // safety limit

        while (ticks < maxTicks) {
            val state = engine.getGameState()
            if (state.isGameOver) break
            if (state.isFinished) break

            // Simular input aleatorio viable
            if (state.isPaused || state.isCelebrating) {
                if (state.isCelebrating) {
                    engine.setCelebrating(false) // simular fin de celebración
                }
                continue
            }

            val r = (ticks * 31 + state.level * 17) % 23

            when {
                r < 4 -> engine.move(com.tetris.game.core.game.Direction.LEFT)
                r < 8 -> engine.move(com.tetris.game.core.game.Direction.RIGHT)
                r < 10 -> engine.rotate(cw = true)
                r < 11 -> engine.rotate(cw = false)
                r < 13 -> engine.softDrop()
                r < 14 -> { engine.hardDrop(); ticks += 3 }
                r == 16 -> engine.hold()
                else -> engine.tick()
            }

            val newState = engine.getGameState()
            if (newState.level > lastLevel) {
                lastLevel = newState.level
            }

            ticks++
        }

        val finalState = engine.getGameState()
        // El juego debe haber terminado (game over o victoria en nivel 25).
        assertTrue("juego terminado", finalState.isGameOver || finalState.isFinished)
        if (finalState.isFinished && !finalState.isGameOver) {
            // Victoria: completar el nivel 25 (líneas >= 250 desde el nivel 1).
            assertTrue("nivel en victoria >= 25", finalState.level >= 25)
            assertTrue("líneas en victoria >= 250", finalState.lines >= 250)
        }
        assertTrue("terminó antes del límite de ticks", ticks < maxTicks)
    }

    @Test
    fun `starter blocks se generan para niveles fin de fase`() {
        val milestones = setOf(5, 10, 15, 20, 25)
        for (level in 1..25) {
            val blocks = StarterBlocks.generate(level, seed = 42L)
            if (level in milestones) {
                assertTrue("nivel $level: debe tener bloques", blocks.isNotEmpty())
                assertTrue("nivel $level: configuración válida", StarterBlocks.isValid(blocks))
            } else {
                assertEquals("nivel $level: sin bloques", 0, blocks.size)
            }
        }
    }

    @Test
    fun `starter blocks no ocupan zona de spawn completa`() {
        for (level in StarterBlocks.MILESTONE_LEVELS) {
            val blocks = StarterBlocks.generate(level, seed = 123L)
            val spawnCols = blocks.filter { it.y in 0..1 }.map { it.x }.toSet()
            val freeCols = (0 until Board.BOARD_COLUMNS).count { it !in spawnCols }
            assertTrue("nivel $level: al menos 2 columnas libres en spawn, hay $freeCols", freeCols >= 2)
        }
    }

    @Test
    fun `las piezas aparecen correctamente en todos los niveles`() {
        val engine = GameEngine()
        engine.startGame()
        for (i in 0 until 70) { // 7 piezas × 10 bags ≈ suficiente
            val state = engine.getGameState()
            assertNotNull("pieza actual no nula en tick $i", state.currentPiece)
            assertTrue("next pieces >= 1", state.nextPieces.isNotEmpty())
            engine.hardDrop()
            if (engine.getGameState().isGameOver || engine.getGameState().isFinished) break
        }
    }
}
