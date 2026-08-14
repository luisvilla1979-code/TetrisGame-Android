package com.tetris.game

import com.tetris.game.data.highscores.ScoreEntry
import com.tetris.game.data.highscores.Top10
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests de la lógica pura del Top 10 (orden, corte e inserción). */
class Top10Test {

    private fun entry(score: Int, initials: String = "AAA") =
        ScoreEntry(initials = initials, score = score, level = 1, lines = 0, dateMillis = 0L)

    @Test
    fun `inserta y ordena por puntuacion descendente`() {
        val result = Top10.insert(
            listOf(entry(500), entry(1000)),
            entry(750)
        )
        assertEquals(listOf(1000, 750, 500), result.map { it.score })
    }

    @Test
    fun `recorta a 10 entradas`() {
        val full = (1..15).map { entry(it * 100) }
        val result = Top10.insert(full, entry(1600))
        assertEquals(10, result.size)
        assertEquals(1600, result.first().score)
        // Se descarta la puntuación más baja (100).
        assertFalse(result.any { it.score == 100 })
    }

    @Test
    fun `qualifies con tabla vacia o incompleta`() {
        assertTrue(Top10.qualifies(emptyList(), 10))
        assertTrue(Top10.qualifies(listOf(entry(50)), 10))
        assertFalse(Top10.qualifies(emptyList(), 0))
    }

    @Test
    fun `qualifies con tabla llena exige superar al ultimo`() {
        val full = (1..10).map { entry(it * 100) } // mejor 1000, peor 100
        assertTrue(Top10.qualifies(full, 101))
        assertFalse(Top10.qualifies(full, 100))
        assertFalse(Top10.qualifies(full, 50))
    }

    @Test
    fun `insertar en tabla llena expulsa al peor`() {
        val full = (1..10).map { entry(it * 100) }
        val result = Top10.insert(full, entry(555, initials = "LUIS"))
        assertEquals(10, result.size)
        assertEquals(1000, result.first().score)
        assertTrue(result.any { it.initials == "LUIS" && it.score == 555 })
        assertFalse(result.any { it.score == 100 })
    }
}
