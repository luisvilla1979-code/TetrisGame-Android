package com.tetris.game

import com.tetris.game.core.game.Board
import com.tetris.game.core.game.CellType
import com.tetris.game.core.game.GarbageSystem
import com.tetris.game.core.game.PieceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests del sistema de basura (garbage) inspirado en el Tetris clásico. */
class GarbageSystemTest {

    @Test
    fun `sin basura antes del nivel 5`() {
        for (level in 1..4) {
            assertEquals("nivel $level no debe tener basura", 0, GarbageSystem.garbageRowsForLevel(level))
            assertTrue(GarbageSystem.generateRows(level, gameSeed = 42L).isEmpty())
        }
    }

    @Test
    fun `la cantidad de basura aumenta de forma progresiva con el nivel`() {
        assertEquals(1, GarbageSystem.garbageRowsForLevel(5))
        assertEquals(1, GarbageSystem.garbageRowsForLevel(9))
        assertEquals(2, GarbageSystem.garbageRowsForLevel(10))
        assertEquals(2, GarbageSystem.garbageRowsForLevel(14))
        assertEquals(3, GarbageSystem.garbageRowsForLevel(15))
        assertEquals(3, GarbageSystem.garbageRowsForLevel(19))
        assertEquals(4, GarbageSystem.garbageRowsForLevel(20))
        assertEquals(4, GarbageSystem.garbageRowsForLevel(30))
        // Nunca más de 4 filas de golpe.
        for (level in 5..100) {
            assertTrue(GarbageSystem.garbageRowsForLevel(level) <= 4)
        }
    }

    @Test
    fun `cada fila de basura tiene al menos un hueco y 10 columnas`() {
        for (level in listOf(5, 10, 15, 20, 25)) {
            val rows = GarbageSystem.generateRows(level, gameSeed = 7L)
            assertEquals(GarbageSystem.garbageRowsForLevel(level), rows.size)
            for (row in rows) {
                assertEquals("cada fila tiene 10 columnas", Board.BOARD_COLUMNS, row.size)
                val holes = row.count { it == null }
                assertTrue("fila con $holes huecos: debe haber 1-2", holes in 1..2)
            }
            assertTrue("total de huecos > 0", GarbageSystem.countHoles(rows) > 0)
        }
    }

    @Test
    fun `las celdas llenas son tipos de pieza validos`() {
        val rows = GarbageSystem.generateRows(10, gameSeed = 3L)
        for (row in rows) {
            for (cell in row) {
                if (cell != null) {
                    assertTrue(PieceType.entries.contains(cell))
                }
            }
        }
    }

    @Test
    fun `el patron se regenera con distribucion distinta por tramo`() {
        // Misma semilla de partida, tramos distintos -> patrones distintos.
        val tier1 = GarbageSystem.generateRows(5, gameSeed = 99L)
        val tier2 = GarbageSystem.generateRows(10, gameSeed = 99L)
        val tier3 = GarbageSystem.generateRows(15, gameSeed = 99L)
        assertNotEquals(tier1, tier2)
        assertNotEquals(tier2, tier3)

        // Mismo tramo y misma semilla -> mismo patrón (determinista).
        assertEquals(
            GarbageSystem.generateRows(7, gameSeed = 99L),
            GarbageSystem.generateRows(7, gameSeed = 99L)
        )
    }

    @Test
    fun `inyeccion en tablero vacio empuja la pila y deja huecos`() {
        val board = Board()
        val rows = GarbageSystem.generateRows(5, gameSeed = 1L) // 1 fila
        assertTrue(board.injectGarbage(rows))
        assertEquals(19, board.stackTop())
        // La fila inyectada tiene al menos un hueco.
        val bottomRow = board.getSnapshot().map { it[19] }
        assertTrue(bottomRow.contains(CellType.EMPTY))
        assertTrue(bottomRow.contains(CellType.FIXED))
    }

    @Test
    fun `inyeccion de varias filas deja espacio para que siga entrando la pieza`() {
        val board = Board()
        val rows = GarbageSystem.generateRows(20, gameSeed = 5L) // 4 filas
        assertTrue(board.injectGarbage(rows))
        assertEquals(16, board.stackTop())
        // La zona de aparición (filas 0-1) queda libre: la partida sigue posible.
        assertTrue(board.stackTop() >= 2)
        val snapshot = board.getSnapshot()
        for (y in 0..1) {
            for (x in 0 until Board.BOARD_COLUMNS) {
                assertEquals(CellType.EMPTY, snapshot[x][y])
            }
        }
    }

    @Test
    fun `inyeccion segura se omite si la pila esta demasiado alta`() {
        val board = Board()
        // Llenamos el tablero casi por completo: solo libres las filas 0-1.
        val pieceType = PieceType.T
        for (y in 2 until Board.BOARD_ROWS) {
            for (x in 0 until Board.BOARD_COLUMNS) {
                board.set(com.tetris.game.core.game.Position(x, y), CellType.FIXED, pieceType)
            }
        }
        assertEquals(2, board.stackTop())
        val rows = GarbageSystem.generateRows(10, gameSeed = 8L) // 2 filas
        assertFalse("no debe inyectar sin espacio seguro", board.injectGarbage(rows))
        assertEquals(2, board.stackTop())
    }
}
