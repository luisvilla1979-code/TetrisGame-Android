package com.tetris.game

import com.tetris.game.core.game.LevelSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests del sistema de niveles clásico y la curva de velocidad RC8.2. */
class LevelSystemTest {

    @Test
    fun `nivel se calcula cada 10 lineas`() {
        assertEquals(1, LevelSystem.levelForLines(0))
        assertEquals(1, LevelSystem.levelForLines(9))
        assertEquals(2, LevelSystem.levelForLines(10))
        assertEquals(2, LevelSystem.levelForLines(19))
        assertEquals(3, LevelSystem.levelForLines(20))
        assertEquals(5, LevelSystem.levelForLines(49))
        assertEquals(6, LevelSystem.levelForLines(50))
    }

    @Test
    fun `objetivo del siguiente nivel es correcto`() {
        assertEquals(10, LevelSystem.goalForLevel(1, 0))
        assertEquals(5, LevelSystem.goalForLevel(1, 5))
        assertEquals(10, LevelSystem.goalForLevel(2, 10))
        assertEquals(8, LevelSystem.goalForLevel(2, 12))
        assertEquals(10, LevelSystem.goalForLevel(3, 20))
    }

    @Test
    fun `gravedad sigue la curva exponencial RC8_2 en los 20 niveles`() {
        // Curva RC8.2: INITIAL × 0.925^(n-1), suelo en 80 ms (nivel 25+).
        val expected = listOf(
            1000L, 925L, 856L, 791L, 732L, 677L, 626L, 579L, 536L, 496L,
            459L, 424L, 392L, 363L, 336L, 311L, 287L, 266L, 246L, 227L
        )
        for (level in 1..20) {
            assertEquals("nivel $level", expected[level - 1], LevelSystem.gravityForLevel(level))
        }
    }

    @Test
    fun `las cinco bandas de dificultad cumplen la especificacion`() {
        // Niveles 1-3 muy cómodos (>= 700 ms), 4-6 comienza la dificultad,
        // 7-10 concentración, 11-15 dificultad alta, 16-20 muy difícil pero justa.
        for (level in 1..3) {
            assertTrue("nivel $level debe ser cómodo", LevelSystem.gravityForLevel(level) >= 700L)
        }
        for (level in 4..6) {
            assertTrue("nivel $level fuera de banda 4-6", LevelSystem.gravityForLevel(level) in 670L..800L)
        }
        for (level in 7..10) {
            assertTrue("nivel $level fuera de banda 7-10", LevelSystem.gravityForLevel(level) in 490L..630L)
        }
        for (level in 11..15) {
            assertTrue("nivel $level fuera de banda 11-15", LevelSystem.gravityForLevel(level) in 330L..460L)
        }
        for (level in 16..20) {
            assertTrue("nivel $level fuera de banda 16-20", LevelSystem.gravityForLevel(level) in 220L..320L)
        }
    }

    @Test
    fun `la velocidad aumenta progresivamente sin mesetas hasta el nivel 25`() {
        var previous = Long.MAX_VALUE
        for (level in 1..25) {
            val gravity = LevelSystem.gravityForLevel(level)
            assertTrue("nivel $level debe caer más rápido que el anterior", gravity < previous)
            previous = gravity
        }
        // A partir del nivel 25 se mantiene el suelo de jugabilidad (no crece).
        for (level in 25..30) {
            val gravity = LevelSystem.gravityForLevel(level)
            assertTrue("nivel $level no debe ser más lento que el anterior", gravity <= previous)
            previous = gravity
        }
    }

    @Test
    fun `la progresion entre niveles es constante en proporcion`() {
        // Razón entre niveles consecutivos siempre ≈ GRAVITY_RATE (±2 % redondeo).
        for (level in 1..19) {
            val current = LevelSystem.gravityForLevel(level).toDouble()
            val next = LevelSystem.gravityForLevel(level + 1).toDouble()
            val ratio = next / current
            assertTrue(
                "nivel $level: ratio $ratio, esperado ~${LevelSystem.GRAVITY_RATE}",
                ratio in LevelSystem.GRAVITY_RATE * 0.98..LevelSystem.GRAVITY_RATE * 1.02
            )
        }
    }

    @Test
    fun `la gravedad nunca baja del suelo de jugabilidad`() {
        for (level in 1..200) {
            val gravity = LevelSystem.gravityForLevel(level)
            assertTrue("nivel $level: $gravity < ${LevelSystem.MIN_SPEED_MS}", gravity >= LevelSystem.MIN_SPEED_MS)
        }
    }

    @Test
    fun `dificultad escala solo la velocidad base sin alterar la progresion`() {
        assertEquals(0.80f, LevelSystem.difficultyFactor(0))
        assertEquals(1f, LevelSystem.difficultyFactor(1))
        assertEquals(1.20f, LevelSystem.difficultyFactor(2))
        assertEquals(1f, LevelSystem.difficultyFactor(99))

        // Nivel 1 (velocidad base): Normal conserva la velocidad actual exacta.
        assertEquals(1000L, LevelSystem.gravityForLevel(1))
        assertEquals(1250L, LevelSystem.gravityForLevel(1, 0.80f))
        assertEquals(833L, LevelSystem.gravityForLevel(1, 1.20f))

        for (level in 1..30) {
            assertTrue(
                "Fácil nivel $level debe caer más lento que Normal",
                LevelSystem.gravityForLevel(level, 0.80f) > LevelSystem.gravityForLevel(level)
            )
            assertTrue(
                "Difícil nivel $level debe caer más rápido que Normal",
                LevelSystem.gravityForLevel(level, 1.20f) < LevelSystem.gravityForLevel(level)
            )
        }

        for (level in 1..8) {
            val deltaNormal = LevelSystem.gravityForLevel(level) - LevelSystem.gravityForLevel(level + 1)
            for (f in listOf(0.80f, 1.20f)) {
                val deltaScaled =
                    LevelSystem.gravityForLevel(level, f) - LevelSystem.gravityForLevel(level + 1, f)
                val ratio = deltaNormal.toFloat() / deltaScaled.toFloat()
                assertTrue(
                    "nivel $level factor $f: ratio $ratio, esperado ~$f",
                    ratio in f * 0.9f..f * 1.1f
                )
            }
        }
    }

    @Test
    fun `el suelo de jugabilidad se escala con la dificultad`() {
        // RC8.2: MIN_SPEED_MS = 80 ms.
        // Normal: 80 ms, Fácil: 100 ms, Difícil: 67 ms.
        assertEquals(80L, LevelSystem.gravityForLevel(200))
        assertEquals(100L, LevelSystem.gravityForLevel(200, 0.80f))
        assertEquals(67L, LevelSystem.gravityForLevel(200, 1.20f))
    }
}
