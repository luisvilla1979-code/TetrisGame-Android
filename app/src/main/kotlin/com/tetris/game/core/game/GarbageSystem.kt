package com.tetris.game.core.game

import kotlin.random.Random

/**
 * Sistema de "garbage" inspirado en el Tetris clásico.
 *
 * La dificultad clásica no solo acelera la caída: en los tramos altos el
 * tablero puede recibir filas de bloques ya colocados con huecos. Aquí:
 *
 * - A partir de [FIRST_GARBAGE_LEVEL], al entrar en un nivel que abre un
 *   **tramo importante de dificultad** (5, 10, 15, 20...) se inyectan filas
 *   de basura desde abajo (empujan la pila hacia arriba, estilo PvP clásico).
 * - La cantidad de filas aumenta con el nivel: 1 (5-9), 2 (10-14), 3 (15-19),
 *   4 (20+), con tope para que el juego siga siendo posible.
 * - Cada tramo regenera el patrón con una **distribución distinta**: la
 *   semilla combina la semilla de la partida con el número de tramo.
 * - Cada fila tiene SIEMPRE entre 1 y 2 huecos (columnas vacías) en posiciones
 *   variadas: la partida nunca queda bloqueada y las filas se pueden limpiar.
 *
 * La inyección real la hace [Board.injectGarbage], que además comprueba que
 * haya espacio seguro para que la pieza siga entrando.
 */
object GarbageSystem {

    /** Nivel a partir del cual el tablero recibe basura. */
    const val FIRST_GARBAGE_LEVEL = 5

    /** Niveles que abren cada tramo de dificultad (5, 10, 15, 20...). */
    const val TIER_STEP = 5

    /** Tramo de dificultad de un nivel (0 = sin basura). */
    fun tierForLevel(level: Int): Int =
        if (level < FIRST_GARBAGE_LEVEL) 0
        else (level - FIRST_GARBAGE_LEVEL) / TIER_STEP + 1

    /**
     * Filas de basura que recibe el tablero al alcanzar un nivel.
     * Progresivo y acotado: nunca más de 4 filas de golpe.
     */
    fun garbageRowsForLevel(level: Int): Int = when {
        level < FIRST_GARBAGE_LEVEL -> 0
        level < 10 -> 1
        level < 15 -> 2
        level < 20 -> 3
        else -> 4
    }

    /**
     * Genera las filas de basura para un nivel.
     *
     * Cada fila es `List<PieceType?>` (10 columnas): `null` = hueco (garantiza
     * al menos 1, a veces 2, en posiciones variadas), el resto son bloques de
     * piezas aleatorias (dan color y variedad al patrón).
     *
     * La semilla es determinista por (partida, tramo): mismo juego y mismo
     * tramo -> mismo patrón; tramos distintos -> patrones distintos.
     */
    fun generateRows(level: Int, gameSeed: Long): List<List<PieceType?>> {
        val count = garbageRowsForLevel(level)
        if (count == 0) return emptyList()
        val rnd = Random(gameSeed xor (tierForLevel(level) * 7919L))
        return List(count) {
            // 1 o 2 huecos por fila, en columnas distintas.
            val holeCount = 1 + rnd.nextInt(2)
            val holes = (0 until Board.BOARD_COLUMNS).shuffled(rnd).take(holeCount).toSet()
            List(Board.BOARD_COLUMNS) { col ->
                if (col in holes) null else PieceType.entries[rnd.nextInt(PieceType.entries.size)]
            }
        }
    }

    /** Total de huecos de un conjunto de filas (para tests de jugabilidad). */
    fun countHoles(rows: List<List<PieceType?>>): Int =
        rows.sumOf { row -> row.count { it == null } }
}
